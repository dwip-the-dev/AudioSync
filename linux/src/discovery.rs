use crate::protocol::DISCOVERY_PORT;
use socket2::{Domain, Protocol, SockAddr, Socket, Type};
use std::net::{IpAddr, Ipv4Addr, SocketAddr, SocketAddrV4};
use std::time::Duration;

pub fn local_ip() -> String {
    // Prefer a non-loopback IPv4.
    if let Ok(ip) = local_ip_address::local_ip() {
        if let IpAddr::V4(v4) = ip {
            return v4.to_string();
        }
    }
    "127.0.0.1".to_string()
}

pub fn broadcast_loop(stop: crossbeam_channel::Receiver<()>, name: String) {
    let socket = Socket::new(Domain::IPV4, Type::DGRAM, Some(Protocol::UDP)).unwrap();
    socket.set_broadcast(true).unwrap();
    socket.set_reuse_address(true).unwrap();
    let bind_addr = SocketAddrV4::new(Ipv4Addr::UNSPECIFIED, 0);
    socket.bind(&bind_addr.into()).unwrap();

    let dest = SocketAddr::V4(SocketAddrV4::new(Ipv4Addr::BROADCAST, DISCOVERY_PORT));
    let ip = local_ip();
    let payload = format!(
        r#"{{"type":"announce","name":"{}","ip":"{}","port":{},"version":"0.1.0"}}"#,
        name, ip, crate::protocol::CONTROL_PORT
    );
    while stop.try_recv().is_err() {
        let dest_sa = SockAddr::from(dest);
        let _ = socket.send_to(payload.as_bytes(), &dest_sa);
        std::thread::sleep(Duration::from_secs(1));
    }
}
