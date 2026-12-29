mod audio;
mod discovery;
mod protocol;
mod server;

use crate::protocol::Quality;
use crate::server::{run_server, SharedState, ServerState};
use crossbeam_channel::unbounded;
use eframe::egui;
use std::sync::{Arc, Mutex};

struct AudioSyncApp {
    state: SharedState,
    quality: Quality,
    server_handle: Option<std::thread::JoinHandle<()>>,
    _disc_handle: Option<std::thread::JoinHandle<()>>,
}

impl AudioSyncApp {
    fn new(cc: &eframe::CreationContext<'_>, state: SharedState) -> Self {
        let (stop_tx, stop_rx) = unbounded();
        let st = state.clone();
        let handle = std::thread::spawn(move || run_server(st, stop_rx));
        // discovery
        let (dtx, drx) = unbounded();
        let name = hostname::get().unwrap_or_default().to_string_lossy().to_string();
        let dhandle = std::thread::spawn(move || discovery::broadcast_loop(drx, name));
        // keep senders alive by leaking? store not needed; threads run until exit
        let _ = (stop_tx, dtx);
        Self { state, quality: Quality::High, server_handle: Some(handle), _disc_handle: Some(dhandle) }
    }
}

impl eframe::App for AudioSyncApp {
    fn update(&mut self, ctx: &egui::Context, _frame: &mut eframe::Frame) {
        // sync quality from UI to state if changed? state quality set on client start; keep
        egui::CentralPanel::default().show(ctx, |ui| {
            ui.heading("AudioSync — PC Audio to Phone");
            ui.label("Run this app, open AudioSync on your phone, tap your PC.");
            ui.separator();

            let st = self.state.lock().unwrap();
            ui.label(format!("Server: {}", if st.running { "running" } else { "stopped" }));
            ui.label(format!("Connected clients: {}", st.clients.len()));
            for c in &st.clients {
                ui.label(format!("  • {} ({})", c.device, c.addr));
            }
            ui.label(format!("Level: {:.3}", st.level));
            ui.separator();
            ui.label("Quality (used for new streams):");
            egui::ComboBox::from_label("Quality")
                .selected_text(self.quality.name())
                .show_ui(ui, |ui| {
                    for q in Quality::all() {
                        ui.selectable_value(&mut self.quality, *q, q.name());
                    }
                });
            // push selected quality to state default
            self.state.lock().unwrap().quality = self.quality;

            ui.separator();
            ui.label("Logs:");
            egui::ScrollArea::vertical().max_height(200.0).show(ui, |ui| {
                for l in &st.logs {
                    ui.label(l);
                }
            });
        });
        ctx.request_repaint_after(std::time::Duration::from_millis(200));
    }
}

fn main() -> eframe::Result<()> {
    env_logger::init();
    let state: SharedState = Arc::new(Mutex::new(ServerState::new()));
    let options = eframe::NativeOptions::default();
    eframe::run_native(
        "AudioSync",
        options,
        Box::new(|cc| Ok(Box::new(AudioSyncApp::new(cc, state)))),
    )
}
EOF
echo done