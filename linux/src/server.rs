use crate::audio::{start_capture, CaptureHandle};
use crate::protocol::*;
use serde_json::json;
use std::io::{BufRead, BufReader, Read, Write};
use std::net::{TcpListener, TcpStream};
use std::sync::{Arc, Mutex};
use std::time::{SystemTime, UNIX_EPOCH};

#[derive(Clone)]
pub struct ClientInfo {
    pub addr: String,
    pub device: String,
}

pub struct ServerState {
    pub running: bool,
    pub quality: Quality,
    pub clients: Vec<ClientInfo>,
    pub level: f32,
    pub logs: Vec<String>,
}

impl ServerState {
    pub fn new() -> Self {
        Self { running: false, quality: Quality::High, clients: vec![], level: 0.0, logs: vec![] }
    }
    pub fn log(&mut self, msg: String) {
        self.logs.push(msg);
        if self.logs.len() > 200 { self.logs.remove(0); }
    }
}

pub type SharedState = Arc<Mutex<ServerState>>;

fn now_us() -> u64 {
    SystemTime::now().duration_since(UNIX_EPOCH).unwrap().as_micros() as u64
}

pub fn run_server(state: SharedState, stop_rx: crossbeam_channel::Receiver<()>) {
    let listener = match TcpListener::bind(("0.0.0.0", CONTROL_PORT)) {
        Ok(l) => l,
        Err(e) => {
            state.lock().unwrap().log(format!("bind failed: {}", e));
            return;
        }
    };
    listener.set_nonblocking(true).unwrap();
    state.lock().unwrap().running = true;
    state.lock().unwrap().log(format!("listening on {}", CONTROL_PORT));

    loop {
        if stop_rx.try_recv().is_ok() { break; }
        match listener.accept() {
            Ok((stream, addr)) => {
                let state = state.clone();
                std::thread::spawn(move || handle_client(stream, addr.to_string(), state));
            }
            Err(ref e) if e.kind() == std::io::ErrorKind::WouldBlock => {
                std::thread::sleep(std::time::Duration::from_millis(50));
            }
            Err(e) => {
                state.lock().unwrap().log(format!("accept error: {}", e));
                std::thread::sleep(std::time::Duration::from_millis(100));
            }
        }
    }
    state.lock().unwrap().running = false;
}

fn handle_client(mut stream: TcpStream, addr: String, state: SharedState) {
    stream.set_nodelay(true).ok();
    let _ = stream.set_read_timeout(Some(std::time::Duration::from_secs(1)));
    let mut reader = BufReader::new(stream.try_clone().unwrap());
    let mut line = String::new();

    // read hello
    let mut device_name = addr.clone();
    // initial welcome
    {
        let msg = ServerMsg::Welcome { name: hostname::get().unwrap_or_default().to_string_lossy().to_string(), version: "0.1.0".into() };
        let mut s = stream.try_clone().unwrap();
        let _ = writeln!(s, "{}", serde_json::to_string(&msg).unwrap());
    }

    // register
    {
        let mut st = state.lock().unwrap();
        st.clients.push(ClientInfo { addr: addr.clone(), device: device_name.clone() });
        st.log(format!("client connected: {}", addr));
    }

    // main loop
    loop {
        line.clear();
        match reader.read_line(&mut line) {
            Ok(0) => break,
            Ok(_) => {}
            Err(ref e) if e.kind() == std::io::ErrorKind::WouldBlock || e.kind() == std::io::ErrorKind::TimedOut => {
                // continue
                continue;
            }
            Err(_) => break,
        }
        let trimmed = line.trim();
        if trimmed.is_empty() { continue; }
        let msg: ControlMsg = match serde_json::from_str(trimmed) {
            Ok(m) => m,
            Err(_) => continue,
        };
        match msg {
            ControlMsg::Hello { device, .. } => {
                device_name = device.clone();
                let mut st = state.lock().unwrap();
                if let Some(c) = st.clients.iter_mut().find(|c| c.addr == addr) {
                    c.device = device;
                }
            }
            ControlMsg::Start { quality } => {
                // update state quality
                state.lock().unwrap().quality = quality;
                state.lock().unwrap().log(format!("start stream {:?} for {}", quality, addr));

                // send format
                let fmt = ServerMsg::Format {
                    sample_rate: quality.sample_rate(),
                    channels: quality.channels(),
                    bits: quality.bits(),
                    float: quality.float(),
                    frame_ms: quality.frame_ms(),
                };
                let mut s = stream.try_clone().unwrap();
                let _ = writeln!(s, "{}", serde_json::to_string(&fmt).unwrap());

                // start capture
                let (tx, rx) = crossbeam_channel::bounded::<Vec<u8>>(64);
                let (ltx, lrx) = crossbeam_channel::bounded::<f32>(8);
                let handle = start_capture(quality, tx, ltx);

                // level forwarder
                let state_level = state.clone();
                std::thread::spawn(move || {
                    while let Ok(v) = lrx.recv() {
                        state_level.lock().unwrap().level = v;
                    }
                });

                // stream frames
                let mut seq: u32 = 0;
                let mut writer = stream.try_clone().unwrap();
                while let Ok(chunk) = rx.recv() {
                    // check stop? client may send stop; but blocking read in other thread. We'll just send.
                    let header = FrameHeader {
                        magic: MAGIC,
                        seq,
                        timestamp_us: now_us(),
                        payload_len: chunk.len() as u32,
                    };
                    // write header as bytes
                    let mut hdr_bytes = [0u8; 20];
                    // magic u32
                    hdr_bytes[0..4].copy_from_slice(&header.magic.to_le_bytes());
                    hdr_bytes[4..8].copy_from_slice(&header.seq.to_le_bytes());
                    hdr_bytes[8..16].copy_from_slice(&header.timestamp_us.to_le_bytes());
                    hdr_bytes[16..20].copy_from_slice(&header.payload_len.to_le_bytes());
                    if writer.write_all(&hdr_bytes).is_err() { break; }
                    if writer.write_all(&chunk).is_err() { break; }
                    let _ = writer.flush();
                    seq = seq.wrapping_add(1);
                }
                handle.stop.store(true, std::sync::atomic::Ordering::Relaxed);
                // drain
                let _ = (tx, rx);
            }
            ControlMsg::Stop => {
                state.lock().unwrap().log(format!("stop from {}", addr));
            }
            ControlMsg::Ping => {
                let mut s = stream.try_clone().unwrap();
                let _ = writeln!(s, "{}", serde_json::to_string(&ServerMsg::Pong).unwrap());
            }
        }
    }

    // unregister
    state.lock().unwrap().clients.retain(|c| c.addr != addr);
    state.lock().unwrap().log(format!("client disconnected: {}", addr));
}
EOF