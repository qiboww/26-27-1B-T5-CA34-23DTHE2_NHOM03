package common;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Kiểm tra giao thức trên một máy, không mở cổng ra LAN hay đọc tệp cá nhân. */
public final class ProtocolDemo {
    private static final int TIMEOUT_MS = 5000;
    private static final List<FileInfo> SAMPLE = List.of(
            new FileInfo("Báo cáo.pdf", 2048), new FileInfo("empty.txt", 0));

    private ProtocolDemo() {}

    public static void main(String[] args) throws Exception {
        var worker = Executors.newSingleThreadExecutor();
        try (var listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            listener.setSoTimeout(TIMEOUT_MS);
            var server = worker.submit(() -> {
                try (Socket peer = listener.accept()) {
                    peer.setSoTimeout(TIMEOUT_MS);
                    var in = new DataInputStream(peer.getInputStream());
                    var out = new DataOutputStream(peer.getOutputStream());
                    expect(Protocol.LIST, in.readUTF());
                    Protocol.writeList(out, SAMPLE);
                    out.flush();
                    expect(Protocol.QUIT, in.readUTF());
                }
                return null;
            });
            try (var socket = new Socket()) {
                socket.connect(new InetSocketAddress(listener.getInetAddress(),
                        listener.getLocalPort()), TIMEOUT_MS);
                socket.setSoTimeout(TIMEOUT_MS);
                var out = new DataOutputStream(socket.getOutputStream());
                var in = new DataInputStream(socket.getInputStream());
                out.writeUTF(Protocol.LIST);
                out.flush();
                var files = Protocol.readList(in);
                if (!files.equals(SAMPLE)) {
                    throw new IOException("Danh sách nhận được khác dữ liệu mẫu");
                }
                System.out.println("LIST OK | " + files.size() + " tệp mẫu");
                files.forEach(file -> System.out.println(file.name() + " (" + file.size() + " B)"));
                out.writeUTF(Protocol.QUIT);
                out.flush();
                if (in.read() != -1) {
                    throw new IOException("Còn dữ liệu sau QUIT");
                }
            }
            server.get(TIMEOUT_MS, TimeUnit.MILLISECONDS);
            System.out.println("QUIT OK | Đã đóng kết nối TCP");
        } finally {
            worker.shutdownNow();
        }
    }

    private static void expect(String expected, String actual) throws IOException {
        if (!expected.equals(actual)) {
            throw new IOException("Chờ " + expected + ", nhận " + actual);
        }
    }
}
