//! LAN candidates are OS-confirmed connected hardware interfaces, never IP-prefix guesses.
use std::net::{IpAddr, Ipv4Addr};

fn eligible(ip: Ipv4Addr, hardware: bool, up: bool, interface_type: u32) -> bool {
    // IANA interface types: Ethernet=6, IEEE 802.11=71.
    hardware && up && matches!(interface_type, 6 | 71)
        && !ip.is_loopback() && !ip.is_link_local() && !ip.is_unspecified()
        && !ip.is_multicast() && !ip.is_broadcast()
}

#[cfg(windows)]
fn physical_lan(interface: &if_addrs::Interface, ip: Ipv4Addr) -> bool {
    use windows::Win32::{Foundation::NO_ERROR, NetworkManagement::{
        IpHelper::{GetIfEntry2, MIB_IF_ROW2}, Ndis::IfOperStatusUp,
    }};
    let Some(index) = interface.index else { return false; };
    let mut row = MIB_IF_ROW2 { InterfaceIndex: index, ..Default::default() };
    // The API initializes a caller-owned row. HardwareInterface is bit 0 of
    // InterfaceAndOperStatusFlags; virtual Ethernet and tunnels do not set it.
    if unsafe { GetIfEntry2(&mut row) } != NO_ERROR { return false; }
    eligible(ip, row.InterfaceAndOperStatusFlags._bitfield & 1 != 0,
        row.OperStatus == IfOperStatusUp, row.Type)
}

#[cfg(not(windows))]
fn physical_lan(_: &if_addrs::Interface, ip: Ipv4Addr) -> bool {
    // This product's hardware metadata adapter is Windows-specific.
    eligible(ip, true, true, 6)
}

pub fn addresses() -> Vec<String> {
    let mut ips: Vec<Ipv4Addr> = if_addrs::get_if_addrs().unwrap_or_default()
        .into_iter().filter_map(|interface| match interface.ip() {
            IpAddr::V4(ip) if physical_lan(&interface, ip) => Some(ip), _ => None,
        }).collect();
    ips.sort();
    ips.dedup();
    ips.into_iter().map(|ip| ip.to_string()).collect()
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn virtual_ethernet_is_rejected_even_with_a_normal_private_ip() {
        for address in ["172.24.144.1", "192.168.1.1", "10.0.0.1"] {
            assert!(!eligible(address.parse().unwrap(), false, true, 6));
        }
    }
    #[test]
    fn physical_wifi_and_ethernet_are_kept_regardless_of_private_subnet() {
        for address in ["172.24.144.1", "192.168.43.93", "10.0.0.1"] {
            for kind in [6, 71] { assert!(eligible(address.parse().unwrap(), true, true, kind)); }
        }
    }
    #[test]
    fn disconnected_tunnels_and_unusable_addresses_are_rejected() {
        let ip = "192.168.43.93".parse().unwrap();
        assert!(!eligible(ip, true, false, 71));
        assert!(!eligible(ip, true, true, 131));
        for address in ["127.0.0.1", "169.254.1.2", "0.0.0.0", "224.0.0.1", "255.255.255.255"] {
            assert!(!eligible(address.parse().unwrap(), true, true, 6));
        }
    }
}
