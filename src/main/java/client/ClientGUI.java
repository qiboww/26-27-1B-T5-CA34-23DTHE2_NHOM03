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

/**
 * Giao diện client. Mọi I/O chạy trong SwingWorker, mọi cập nhật giao diện chạy trên EDT.
 *
 * @author 2280600436
 */
public final class ClientGUI extends JFrame {
    private final JTextField hostField = new JTextField("127.0.0.1", 12);
    private final JTextField portField = new JTextField(String.valueOf(Protocol.DEFAULT_PORT), 5);
    private final JButton connectButton = Theme.button("Kết nối", true);
    private final JButton disconnectButton = Theme.button("Ngắt", false);
    private final JButton refreshButton = Theme.button("Làm mới", false);
    private final JButton chooseButton = Theme.button("Chọn tệp…", false);
    private final JButton uploadButton = Theme.button("Tải lên", true);
    private final JButton downloadButton = Theme.button("Tải xuống…", false);
    private final JLabel selectedLabel = new JLabel("Kéo thả tệp vào đây hoặc bấm Chọn tệp");
    private final JLabel statusLabel = new JLabel("Chưa kết nối");
    private final JLabel hintLabel = new JLabel();
    private final JLabel badgeLabel = new Theme.StatusDot();
    private final JProgressBar progressBar = new JProgressBar(0, 100);
    private final DefaultTableModel model = new DefaultTableModel(new Object[] {"Tên tệp", "Kích thước"}, 0) {
        @Override public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override public Class<?> getColumnClass(int column) {
            return column == 1 ? Size.class : String.class;
        }
    };
    private final JTable table = Theme.table(model);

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

        var title = new JLabel("Kho tệp của nhóm mình");
        title.setFont(Theme.font(java.awt.Font.BOLD, 24));
        title.setForeground(Theme.CYAN);
        var subtitle = new JLabel("Nhóm 03 gửi nhau vài tệp, nén GZIP và mã hóa AES-256-GCM khi truyền.");
        subtitle.setForeground(Theme.MUTED);
        var titles = new JPanel(new GridLayout(0, 1));
        titles.setOpaque(false);
        titles.add(title);
        titles.add(subtitle);
        badgeLabel.setFont(Theme.font(java.awt.Font.BOLD, 13));
        var header = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(java.awt.Graphics graphics) {
                var g2 = (java.awt.Graphics2D) graphics.create();
                g2.setPaint(new java.awt.GradientPaint(0, 0, Theme.BG, getWidth(), 0, new java.awt.Color(0x2A2350)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        header.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));
        header.add(titles, BorderLayout.WEST);
        var badgeBox = new JPanel(new java.awt.GridBagLayout());
        badgeBox.setOpaque(false);
        badgeBox.add(badgeLabel);
        header.add(badgeBox, BorderLayout.EAST);

        var inputs = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        inputs.setOpaque(false);
        inputs.add(Theme.field(hostField, "terminal", "IP SERVER"));
        inputs.add(javax.swing.Box.createHorizontalStrut(20));
        inputs.add(Theme.field(portField, "plug", "CỔNG"));

        hintLabel.setFont(Theme.font(java.awt.Font.BOLD, 13));
        hintLabel.setForeground(Theme.TEXT);
        hintLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(0, 20, 0, 0)));

        connectButton.putClientProperty("tone", new java.awt.Color(0x34D38A));
        connectButton.setIcon(Theme.glyph("check"));
        disconnectButton.setText("Ngắt kết nối");
        disconnectButton.putClientProperty("tone", new java.awt.Color(0xE8606A));
        disconnectButton.setIcon(Theme.glyph("ban"));
        var buttons = new JPanel(new java.awt.GridBagLayout());
        buttons.setOpaque(false);
        buttons.add(connectButton);
        buttons.add(disconnectButton);

        var connection = Theme.glassCard(new BorderLayout(20, 0));
        connection.add(inputs, BorderLayout.WEST);
        connection.add(hintLabel);
        connection.add(buttons, BorderLayout.EAST);

        table.setBackground(Theme.SURFACE);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        Theme.style(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(520);
        table.getColumnModel().getColumn(1).setPreferredWidth(140);
        var scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        var bar = scroll.getVerticalScrollBar();
        bar.setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
            @Override protected void configureScrollBarColors() {
                thumbColor = Theme.LINE;
                trackColor = Theme.SURFACE;
            }

            @Override protected JButton createDecreaseButton(int orientation) {
                return none();
            }

            @Override protected JButton createIncreaseButton(int orientation) {
                return none();
            }

            private JButton none() {
                var button = new JButton();
                button.setPreferredSize(new java.awt.Dimension());
                return button;
            }
        });
        bar.setPreferredSize(new java.awt.Dimension(8, 0));
        scroll.getViewport().setBackground(Theme.SURFACE);
        var listCard = Theme.card(new BorderLayout());
        listCard.add(scroll);
        var search = new JTextField();
        search.setToolTipText("Gõ để tìm theo tên tệp");
        search.setBackground(Theme.BG);
        search.setForeground(Theme.TEXT);
        search.setCaretColor(Theme.TEXT);
        search.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        var searchRow = new JPanel(new BorderLayout(10, 0));
        searchRow.setOpaque(false);
        searchRow.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        searchRow.add(label("Tìm tệp"), BorderLayout.WEST);
        searchRow.add(search);
        listCard.add(searchRow, BorderLayout.NORTH);

        var side = Theme.card(new GridLayout(0, 1, 0, 8));
        String[][] kinds = {{"Tất cả tệp", ""}, {"Tài liệu", "docx?|txt|pdf|xlsx?|pptx?"},
                {"Hình ảnh", "png|jpe?g|gif"}, {"Tệp nén", "zip|rar|7z"}};
        var filters = new JButton[kinds.length];
        String[] chosen = {""};
        Runnable applyFilter = () -> {
            var sorter = (javax.swing.table.TableRowSorter<?>) table.getRowSorter();
            String text = search.getText().trim().toLowerCase();
            String kind = chosen[0];
            sorter.setRowFilter(new javax.swing.RowFilter<Object, Object>() {
                @Override public boolean include(Entry<?, ?> entry) {
                    String name = entry.getStringValue(0).toLowerCase();
                    return name.contains(text) && (kind.isEmpty() || name.matches(".*\\.(" + kind + ")"));
                }
            });
        };
        for (int i = 0; i < kinds.length; i++) {
            var filter = Theme.button(kinds[i][0], false);
            int index = i;
            filter.putClientProperty("active", i == 0);
            filter.addActionListener(e -> {
                chosen[0] = kinds[index][1];
                for (var other : filters) {
                    other.putClientProperty("active", other == filter);
                    other.repaint();
                }
                applyFilter.run();
            });
            filters[i] = filter;
            side.add(filter);
        }
        var total = label("0 tệp");
        side.add(total);
        model.addTableModelListener(e -> total.setText(model.getRowCount() + " tệp trên server"));
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { applyFilter.run(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { applyFilter.run(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { applyFilter.run(); }
        });
        var sidePanel = new JPanel(new BorderLayout());
        sidePanel.setOpaque(false);
        sidePanel.add(side, BorderLayout.NORTH);

        var left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(refreshButton);
        left.add(downloadButton);
        var right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(selectedLabel);
        right.add(chooseButton);
        right.add(uploadButton);
        var actions = new JPanel(new BorderLayout());
        actions.setOpaque(false);
        actions.add(left, BorderLayout.WEST);
        actions.add(right, BorderLayout.EAST);

        selectedLabel.setForeground(Theme.MUTED);
        selectedLabel.setPreferredSize(new java.awt.Dimension(300, 24));
        selectedLabel.setHorizontalAlignment(JLabel.RIGHT);
        statusLabel.setForeground(Theme.TEXT);
        statusLabel.setFont(Theme.font(java.awt.Font.BOLD, 13));
        progressBar.setUI(new Theme.SoftProgress());
        progressBar.setForeground(Theme.ACCENT);
        progressBar.setBackground(Theme.LINE);
        progressBar.setBorderPainted(false);
        progressBar.setPreferredSize(new java.awt.Dimension(0, 26));
        progressBar.setOpaque(false);
                var note = label(" ");
        note.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        statusLabel.setIconTextGap(8);
        // Dấu tích và chú thích chỉ hiện khi truyền tệp thành công.
        statusLabel.addPropertyChangeListener("text", e -> {
            String status = statusLabel.getText();
            boolean done = status.startsWith("Đã tải lên") || status.startsWith("Đã lưu");
            statusLabel.setIcon(done ? Theme.CHECK : null);
            statusLabel.setForeground(done ? Theme.GREEN : Theme.TEXT);
            note.setText(done ? "Đường truyền an toàn • Mã hóa AES-GCM, SHA-256 trùng khớp" : " ");
        });
        var info = Theme.glowCard(new GridLayout(0, 1, 0, 2));
        info.add(statusLabel);
        info.add(progressBar);
        info.add(note);

        var bottom = new JPanel(new BorderLayout(0, 12));
        bottom.setOpaque(false);
        bottom.add(actions, BorderLayout.NORTH);
        bottom.add(info, BorderLayout.SOUTH);
        var body = new JPanel(new BorderLayout(12, 12));
        body.setBackground(Theme.BG);
        body.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        body.add(connection, BorderLayout.NORTH);
        body.add(listCard, BorderLayout.CENTER);
        body.add(sidePanel, BorderLayout.WEST);
        body.add(bottom, BorderLayout.SOUTH);
        var content = new JPanel(new BorderLayout());
        content.add(header, BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);
        setContentPane(content);
        var drop = new javax.swing.TransferHandler() {
            @Override public boolean canImport(TransferSupport support) {
                return !busy && support.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
            }

            @Override public boolean importData(TransferSupport support) {
                if (!canImport(support)) {
                    return false;
                }
                try {
                    var files = (List<?>) support.getTransferable()
                            .getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
                    if (files.size() != 1 || !(files.get(0) instanceof File file) || !file.isFile()) {
                        showError("Mỗi lần kéo thả một tệp thôi nhé.");
                        return false;
                    }
                    uploadFile = file; // Giống Chọn tệp: còn phải bấm Tải lên.
                    selectedLabel.setText(file.getName());
                    updateButtons();
                    return true;
                } catch (java.awt.datatransfer.UnsupportedFlavorException | IOException e) {
                    showError("Không đọc được tệp vừa thả.");
                    return false;
                }
            }
        };
        content.setTransferHandler(drop);
        table.setTransferHandler(drop);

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
        setSize(1040, 700);
        setMinimumSize(new java.awt.Dimension(900, 620));
        setLocationRelativeTo(null);
    }

    private static JLabel label(String text) {
        var label = new JLabel(text);
        label.setForeground(Theme.MUTED);
        return label;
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
            statusLabel.setText("Đã tải lên thành công: " + result.name());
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
        badgeLabel.setText(connected ? "Đã kết nối" : "Ngoại tuyến");
        badgeLabel.setForeground(connected ? Theme.GREEN : Theme.MUTED);
        hintLabel.setText(connected ? "Đã kết nối, tệp được mã hóa khi truyền" : "Nhập IP và cổng rồi bấm Kết nối");
        connectButton.setText(connected ? "Đang kết nối" : "Kết nối");
        connectButton.putClientProperty("lit", connected);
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
