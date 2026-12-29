use serde::{Deserialize, Serialize};

pub const MAGIC: u32 = 0x4153_594E; // "ASYN"
pub const DISCOVERY_PORT: u16 = 45454;
pub const CONTROL_PORT: u16 = 45455;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub enum Quality {
    Low,      // 22050 Hz, 1 ch, 16-bit
    Medium,   // 44100 Hz, 2 ch, 16-bit
    High,     // 48000 Hz, 2 ch, 16-bit
    Ultra,    // 96000 Hz, 2 ch, 16-bit
    Insane,   // 96000 Hz, 2 ch, 32-bit float
}

impl Quality {
    pub fn sample_rate(&self) -> u32 {
        match self {
            Quality::Low => 22050,
            Quality::Medium => 44100,
            Quality::High => 48000,
            Quality::Ultra | Quality::Insane => 96000,
        }
    }
    pub fn channels(&self) -> u16 {
        match self {
            Quality::Low => 1,
            _ => 2,
        }
    }
    pub fn bits(&self) -> u16 {
        match self {
            Quality::Insane => 32,
            _ => 16,
        }
    }
    pub fn float(&self) -> bool {
        matches!(self, Quality::Insane)
    }
    pub fn frame_ms(&self) -> u32 { 10 }
    pub fn all() -> &'static [Quality] {
        &[Quality::Low, Quality::Medium, Quality::High, Quality::Ultra, Quality::Insane]
    }
    pub fn name(&self) -> &'static str {
        match self {
            Quality::Low => "Low (22k/mono/16)",
            Quality::Medium => "Medium (44k/stereo/16)",
            Quality::High => "High (48k/stereo/16)",
            Quality::Ultra => "Ultra (96k/stereo/16)",
            Quality::Insane => "Insane (96k/stereo/32f)",
        }
    }
}

#[derive(Serialize, Deserialize, Debug)]
#[serde(tag = "type")]
pub enum ControlMsg {
    Hello { device: String, app_version: String },
    Start { quality: Quality },
    Stop,
    Ping,
}

#[derive(Serialize, Deserialize, Debug)]
#[serde(tag = "type")]
pub enum ServerMsg {
    Welcome { name: String, version: String },
    Format { sample_rate: u32, channels: u16, bits: u16, float: bool, frame_ms: u32 },
    Error { message: String },
    Pong,
}

/// Binary frame header sent over TCP before each PCM chunk.
#[repr(C, packed)]
#[derive(Clone, Copy)]
pub struct FrameHeader {
    pub magic: u32,
    pub seq: u32,
    pub timestamp_us: u64,
    pub payload_len: u32,
}
EOF