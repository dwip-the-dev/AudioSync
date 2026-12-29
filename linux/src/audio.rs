use crate::protocol::Quality;
use libpulse_binding as pulse;
use libpulse_simple_binding as psimple;
use pulse::sample::{Spec, Format};
use pulse::stream::Direction;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;

pub struct CaptureHandle {
    pub stop: Arc<AtomicBool>,
}

pub fn start_capture(
    quality: Quality,
    tx: crossbeam_channel::Sender<Vec<u8>>,
    level_tx: crossbeam_channel::Sender<f32>,
) -> CaptureHandle {
    let stop = Arc::new(AtomicBool::new(false));
    let stop_clone = stop.clone();
    std::thread::spawn(move || {
        let format = if quality.float() { Format::F32le } else { Format::S16le };
        let spec = Spec {
            format,
            channels: quality.channels() as u8,
            rate: quality.sample_rate(),
        };
        if !spec.is_valid() {
            log::error!("invalid pulse spec");
            return;
        }
        let simple = match psimple::Simple::new(
            None,
            "AudioSync",
            Direction::Record,
            Some("@DEFAULT_MONITOR@"),
            "AudioSync capture",
            &spec,
            None,
            None,
        ) {
            Ok(s) => s,
            Err(e) => {
                log::error!("pulse open failed: {:?}", e);
                return;
            }
        };

        let frame_ms = quality.frame_ms();
        let bytes_per_sample = if quality.float() { 4usize } else { 2usize };
        let frame_samples = (quality.sample_rate() as usize * quality.channels() as usize * frame_ms as usize) / 1000;
        let frame_bytes = frame_samples * bytes_per_sample;
        let mut buf = vec![0u8; frame_bytes];

        while !stop_clone.load(Ordering::Relaxed) {
            match simple.read(&mut buf) {
                Ok(()) => {
                    // compute RMS level
                    let mut sumsq: f64 = 0.0;
                    let n = buf.len() / bytes_per_sample;
                    if quality.float() {
                        for i in 0..n {
                            let v = f32::from_le_bytes([
                                buf[i*4], buf[i*4+1], buf[i*4+2], buf[i*4+3],
                            ]);
                            sumsq += (v as f64) * (v as f64);
                        }
                    } else {
                        for i in 0..n {
                            let v = i16::from_le_bytes([buf[i*2], buf[i*2+1]]) as f64 / 32768.0;
                            sumsq += v * v;
                        }
                    }
                    let rms = if n > 0 { (sumsq / n as f64).sqrt() as f32 } else { 0.0 };
                    let _ = level_tx.try_send(rms);
                    if tx.send(buf.clone()).is_err() {
                        break;
                    }
                }
                Err(e) => {
                    log::error!("pulse read failed: {:?}", e);
                    std::thread::sleep(std::time::Duration::from_millis(100));
                }
            }
        }
    });
    CaptureHandle { stop }
}
