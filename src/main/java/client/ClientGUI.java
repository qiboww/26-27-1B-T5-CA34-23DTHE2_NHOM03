package client;

import common.FileInfo;
import common.Protocol;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;

/** Giao diện client. Mọi I/O chạy trong SwingWorker, mọi cập nhật giao diện chạy trên EDT. */
public final class ClientGUI extends JFrame {
    private final JTextField hostField = new JTextField("127.0.0.1", 12);
    private final JTextField portField = new JTextField(String.valueOf(Protocol.DEFAULT_PORT), 5);
    private final JButton connectButton = new JButton("Kết nối");
    private final JButton disconnectButton = new JButton("Ngắt");
    private final JButton refreshButton = new JButton("Làm mới");
    private final JButton chooseButton = new JButton("Chọn tệp…");
    private final JButton uploadButton = new JButton("Tải lên");
    private final JButton downloadButton = new JButton("Tải xuống…");
    private final JLabel selectedLabel = new JLabel("Chưa chọn tệp để tải lên");
    private final JLabel statusLabel = new JLabel("Chưa kết nối");
    private final JProgressBar progressBar = new JProgressBar(0, 100);
    private final DefaultTableModel model = new DefaultTableModel(new Object[] {"Tên tệp", "Kích thước"}, 0) {
        @Override public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override public Class<?> getColumnClass(int column) {
            return column == 1 ? Size.class : String.class;
        }
    };
    private final JTable table = new JTable(model);

    private FileClient client; // Chỉ truy cập trên EDT.
    private boolean busy;
    private File uploadFile;

    /** Giữ số byte để bảng sắp xếp đúng, hiển thị dạng dễ đọc. */
    private record Size(long bytes) implements Comparable<Size> {
        @Override public int compareTo(Size other) {
            return Long.compare(bytes, other.bytes);
        }

        @Override public String toString() {
            if (bytes < 1024) {
                return bytes + " B";
            }
            if (bytes < 1024 * 1024) {
                return String.format("%.1f KB", bytes / 1024.0);
            }
            return String.format("%.1f MB", bytes / (1024.0 * 1024));
        }
    }

    private interface Task<T> {
        T run(Progress progress) throws Exception;
    }

    private interface Progress {
        void percent(int value);
        void stage(String text);
    }

    public ClientGUI() {
        super("Nhóm 03 • File Sharing");

        var connection = new JPanel(new FlowLayout(FlowLayout.LEFT));
        connection.add(new JLabel("IP server"));
        connection.add(hostField);
        connection.add(new JLabel("Cổng"));
        connection.add(portField);
        connection.add(connectButton);
        connection.add(disconnectButton);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(24);
        table.getColumnModel().getColumn(0).setPreferredWidth(480);
        table.getColumnModel().getColumn(1).setPreferredWidth(120);

        var actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(refreshButton);
        actions.add(downloadButton);
        actions.add(chooseButton);
        actions.add(uploadButton);
        actions.add(selectedLabel);

        progressBar.setStringPainted(true);
        var bottom = new JPanel(new GridLayout(0, 1, 0, 4));
        bottom.add(actions);
        bottom.add(progressBar);
        bottom.add(statusLabel);

        var content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        content.add(connection, BorderLayout.NORTH);
        content.add(new JScrollPane(table), BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        setContentPane(content);

        connectButton.addActionListener(e -> connect());
        disconnectButton.addActionListener(e -> disconnect());
        refreshButton.addActionListener(e -> refresh());
        chooseButton.addActionListener(e -> chooseFile());
        uploadButton.addActionListener(e -> upload());
        downloadButton.addActionListener(e -> download());
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                if (client != null) {
                    client.close(); // Đóng socket, server nhận EOF. Không chặn EDT.
                }
            }
        });
        updateButtons();
        setSize(760, 480);
        setLocationRelativeTo(null);
    }

    private void connect() {
        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            port = -1;
        }
        if (host.isEmpty() || port < 1 || port > 65535) {
            showError("Nhập IP server và cổng từ 1 đến 65535.");
            return;
        }
        if (client != null) {
            client.close();
        }
        client = new FileClient();
        model.setRowCount(0);
        int target = port;
        FileClient current = client;
        run("Đang kết nối…", progress -> {
            current.connect(host, target);
            return current.list();
        }, files -> {
            showFiles(files);
            statusLabel.setText("Đã kết nối " + host + ":" + target + " • " + files.size() + " tệp");
        });
    }

    private void disconnect() {
        FileClient current = client;
        if (current == null) {
            return;
        }
        client = null;
        model.setRowCount(0);
        progressBar.setIndeterminate(false);
        progressBar.setValue(0);
        statusLabel.setText("Đã ngắt kết nối");
        if (busy) {
            current.close(); // Hủy lệnh đang chạy, worker sẽ tự kết thúc.
            busy = false;
        } else {
            new SwingWorker<Void, Void>() {
                @Override protected Void doInBackground() throws IOException {
                    current.quit();
                    return null;
                }
            }.execute();
        }
        updateButtons();
    }

    private void refresh() {
        FileClient current = client;
        run("Đang tải danh sách…", progress -> current.list(), files -> {
            showFiles(files);
            statusLabel.setText("Đã làm mới • " + files.size() + " tệp");
        });
    }

    private void chooseFile() {
        var chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            uploadFile = chooser.getSelectedFile();
            selectedLabel.setText(uploadFile.getName());
            updateButtons();
        }
    }

    private void upload() {
        FileClient current = client;
        Path source = uploadFile.toPath();
        run("Đang chuẩn bị…", progress -> {
            String saved = current.upload(source, progress::percent, progress::stage);
            return new Uploaded(saved, current.list());
        }, result -> {
            showFiles(result.files());
            statusLabel.setText("Tải lên xong: " + result.name());
        });
    }

    private record Uploaded(String name, List<FileInfo> files) {}

    private void download() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return;
        }
        String name = (String) model.getValueAt(table.convertRowIndexToModel(row), 0);
        var chooser = new JFileChooser();
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), name));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path target = chooser.getSelectedFile().toPath();
        FileClient current = client;
        if (current == null) {
            return;
        }
        run("Đang chuẩn bị…", progress -> {
            current.download(name, target, progress::percent, progress::stage);
            return target;
        }, saved -> statusLabel.setText("Đã lưu: " + saved));
    }

    /** Chạy một việc I/O ở luồng nền và khóa các nút cho đến khi xong. */
    private <T> void run(String startText, Task<T> task, Consumer<T> onSuccess) {
        FileClient owner = client;
        busy = true;
        progressBar.setValue(0);
        progressBar.setIndeterminate(true);
        statusLabel.setText(startText);
        updateButtons();

        var worker = new SwingWorker<T, String>() {
            @Override protected T doInBackground() throws Exception {
                return task.run(new Progress() {
                    @Override public void percent(int value) {
                        setProgress(value);
                    }

                    @Override public void stage(String text) {
                        publish(text);
                    }
                });
            }

            @Override protected void process(List<String> texts) {
                if (owner == client && !isDone()) {
                    String text = texts.get(texts.size() - 1);
                    statusLabel.setText(text);
                    // Các bước không đo được phần trăm thì cho thanh chạy liên tục.
                    progressBar.setIndeterminate(!text.startsWith("Đang mã hóa")
                            && !text.startsWith("Đang nhận"));
                }
            }

            @Override protected void done() {
                if (owner != client) {
                    return; // Người dùng đã ngắt hoặc kết nối phiên khác.
                }
                busy = false;
                progressBar.setIndeterminate(false);
                try {
                    T result = get();
                    progressBar.setValue(100);
                    onSuccess.accept(result);
                } catch (ExecutionException e) {
                    progressBar.setValue(0);
                    fail(e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                updateButtons();
            }
        };
        worker.addPropertyChangeListener(event -> {
            if ("progress".equals(event.getPropertyName()) && owner == client) {
                progressBar.setIndeterminate(false);
                progressBar.setValue((Integer) event.getNewValue());
            }
        });
        worker.execute();
    }

    private void fail(Throwable error) {
        String message = describe(error);
        if (client != null && !client.isConnected()) {
            model.setRowCount(0);
            message += "\nPhiên đã đóng. Bấm Kết nối để thử lại.";
            statusLabel.setText("Mất kết nối");
        } else {
            statusLabel.setText("Thao tác không thành công");
        }
        updateButtons();
        showError(message);
    }

    private static String describe(Throwable error) {
        String message = String.valueOf(error.getMessage());
        if (error instanceof ConnectException) {
            return "Không kết nối được. Kiểm tra IP, cổng, server và firewall.";
        }
        if (error instanceof UnknownHostException) {
            return "Không tìm thấy máy chủ: " + message;
        }
        if (error instanceof SocketTimeoutException) {
            return "Server không phản hồi (hết thời gian chờ).";
        }
        if (error instanceof FileAlreadyExistsException) {
            return "Đã có tệp này, hãy chọn tên khác:\n" + message;
        }
        if (message.endsWith("ERR EXISTS")) {
            return "Server đã có tệp cùng tên. Hãy đổi tên rồi thử lại.";
        }
        if (message.endsWith("ERR NOT_FOUND")) {
            return "Tệp không còn trên server. Hãy làm mới danh sách.";
        }
        if (message.endsWith("ERR KEY_REQUIRED")) {
            return "Server chưa có khóa (chạy --init-key rồi khởi động lại).";
        }
        if (message.endsWith("ERR INVALID_NAME")) {
            return "Server không chấp nhận tên tệp này.";
        }
        if (message.endsWith("ERR UNAVAILABLE")) {
            return "Server không đọc được tệp.";
        }
        if (message.endsWith("ERR TOO_MANY_FILES")) {
            return "Kho trên server có quá nhiều tệp.";
        }
        if (message.endsWith("TRANSFER_FAILED")) {
            return "Server không nhận được tệp. Kiểm tra khóa hai bên có trùng nhau không.";
        }
        return error.getMessage() == null ? "Mất kết nối với server." : message;
    }

    private void showFiles(List<FileInfo> files) {
        model.setRowCount(0);
        for (FileInfo file : files) {
            model.addRow(new Object[] {file.name(), new Size(file.size())});
        }
    }

    private void updateButtons() {
        boolean connected = client != null && client.isConnected();
        boolean idle = !busy;
        hostField.setEnabled(idle && !connected);
        portField.setEnabled(idle && !connected);
        connectButton.setEnabled(idle && !connected);
        disconnectButton.setEnabled(client != null && (busy || connected));
        refreshButton.setEnabled(idle && connected);
        chooseButton.setEnabled(idle);
        uploadButton.setEnabled(idle && connected && uploadFile != null);
        downloadButton.setEnabled(idle && connected && table.getSelectedRow() >= 0);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Lỗi", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException e) {
                System.err.println("Dùng giao diện Swing mặc định: " + e.getMessage());
            }
            new ClientGUI().setVisible(true);
        });
    }
}
