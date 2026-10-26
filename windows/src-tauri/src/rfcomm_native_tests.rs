use super::*;
use std::{net::{TcpListener, TcpStream}, os::windows::io::IntoRawSocket};
use tokio::{io::{AsyncReadExt, AsyncWriteExt}, time::timeout};

fn pair() -> (Arc<Socket>, tokio::net::TcpStream) {
    let runtime = Winsock::start().unwrap();
    let listener = TcpListener::bind("127.0.0.1:0").unwrap();
    let client = TcpStream::connect(listener.local_addr().unwrap()).unwrap();
    let (peer, _) = listener.accept().unwrap();
    peer.set_nonblocking(true).unwrap();
    let socket = Arc::new(Socket { handle: SOCKET(client.into_raw_socket() as usize), _runtime: runtime });
    socket.nonblocking().unwrap();
    // A small send buffer and payload larger than both transport buffers exercise partial sends/backpressure.
    check(unsafe { setsockopt(socket.handle, SOL_SOCKET, SO_SNDBUF, Some(&1024i32.to_ne_bytes())) }, "test send buffer").unwrap();
    (socket, tokio::net::TcpStream::from_std(peer).unwrap())
}

#[test]
fn radio_selection_refuses_invalid_and_ambiguous_addresses() {
    assert_eq!(unique_address(&[0x24abcdef1234]).unwrap(), 0x24abcdef1234);
    for addresses in [vec![], vec![0], vec![0x010000000001], vec![1 << 48], vec![0x24abcdef1234, 0x44abcdef1234]] {
        assert!(unique_address(&addresses).is_err(), "{addresses:?}");
    }
}

#[tokio::test]
async fn native_bridge_bidirectional_bytes_survive_backpressure() {
    let (socket, mut peer) = pair();
    let weak = Arc::downgrade(&socket);
    let (stream, guard) = bridge(socket).unwrap();
    let a: Vec<u8> = (0..1_048_593).map(|i| (i % 251) as u8).collect();
    let b: Vec<u8> = (0..1_048_607).map(|i| (i % 239) as u8).collect();
    let (mut local_read, mut local_write) = tokio::io::split(stream);
    let (mut peer_read, mut peer_write) = peer.split();
    let mut incoming = vec![0; b.len()];
    let mut outgoing = vec![0; a.len()];
    timeout(Duration::from_secs(15), async {
        tokio::try_join!(local_write.write_all(&a), peer_read.read_exact(&mut outgoing), peer_write.write_all(&b), local_read.read_exact(&mut incoming)).unwrap();
    }).await.unwrap();
    assert_eq!(incoming, b);
    assert_eq!(outgoing, a);
    drop(guard);
    timeout(Duration::from_secs(2), async { while weak.upgrade().is_some() { tokio::task::yield_now().await; } }).await.unwrap();
}

#[tokio::test]
async fn native_bridge_drop_closes_peer_and_unblocks_saturated_writer() {
    let (socket, mut peer) = pair();
    let weak = Arc::downgrade(&socket);
    let (mut stream, guard) = bridge(socket).unwrap();
    let writer = tokio::spawn(async move { stream.write_all(&vec![7; 8 * 1024 * 1024]).await });
    tokio::time::sleep(Duration::from_millis(75)).await;
    assert!(!writer.is_finished());
    drop(guard);
    assert!(timeout(Duration::from_secs(2), writer).await.unwrap().unwrap().is_err());
    let mut bytes = Vec::new();
    // Pending bytes may drain before EOF, or Windows may report connection reset.
    let _ = timeout(Duration::from_secs(2), peer.read_to_end(&mut bytes)).await.unwrap();
    assert!(bytes.len() < 8 * 1024 * 1024);
    timeout(Duration::from_secs(2), async { while weak.upgrade().is_some() { tokio::task::yield_now().await; } }).await.unwrap();
}

#[tokio::test]
async fn native_bridge_remote_close_ends_stream_and_releases_tasks() {
    let (socket, peer) = pair();
    let weak = Arc::downgrade(&socket);
    let (mut stream, guard) = bridge(socket).unwrap();
    drop(peer);
    assert_eq!(timeout(Duration::from_secs(2), stream.read(&mut [0; 1])).await.unwrap().unwrap(), 0);
    drop(guard);
    timeout(Duration::from_secs(2), async { while weak.upgrade().is_some() { tokio::task::yield_now().await; } }).await.unwrap();
}
