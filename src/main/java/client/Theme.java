package client;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Màu sắc và thành phần vẽ riêng cho giao diện client.
 *
 * @author 2280600436
 */
final class Theme {
    static final Color HEADER = new Color(0x2F3A5C), ACCENT = new Color(0x8B7CF6), BG = new Color(0x121829);
    static final Color TEXT = new Color(0xEEF1FA), MUTED = new Color(0x93A0BD), LINE = new Color(0x333D57);
    static final Color GREEN = new Color(0x4ADE9A), SURFACE = new Color(0x1D2539), CYAN = new Color(0x5EE0D8);

    static Font font(int style, int size) {
        return new Font("Segoe UI", style, size);
    }

    /** Nút viên thuốc: đổi màu từ từ khi rê chuột, lún nhẹ khi bấm. */
    static JButton button(String text, boolean primary) {
        JButton b = new JButton(text) {
            private float glow;
            private final Timer fade = new Timer(16, e -> step());

            private void step() {
                float goal = isEnabled() && getModel().isRollover() ? 1 : 0;
                glow = goal > glow ? Math.min(goal, glow + 0.12f) : Math.max(goal, glow - 0.12f);
                if (glow == goal) {
                    ((Timer) fadeTimer()).stop();
                }
                repaint();
            }

            private Timer fadeTimer() {
                return fade;
            }

            {
                getModel().addChangeListener(e -> fade.start());
            }

            @Override protected void paintComponent(Graphics g) {
                if (getClientProperty("tone") instanceof Color tone) {
                    boolean lit = isEnabled() || Boolean.TRUE.equals(getClientProperty("lit"));
                    Graphics2D g2 = smooth(g);
                    int w = getWidth(), h = getHeight() - 6;
                    for (int i = 3; lit && i > 0; i--) {
                        g2.setColor(new Color(tone.getRed(), tone.getGreen(), tone.getBlue(), 22));
                        g2.fillRoundRect(3 - i, 3 - i, w - 6 + 2 * i, h + 2 * i, h + 2 * i, h + 2 * i);
                    }
                    g2.setColor(mix(SURFACE, tone, lit ? 0.35f + 0.2f * glow : 0.1f));
                    g2.fillRoundRect(3, 3, w - 7, h, h, h);
                    g2.setColor(lit ? tone : LINE);
                    g2.drawRoundRect(3, 3, w - 7, h, h, h);
                    g2.dispose();
                    setForeground(lit ? Color.WHITE : MUTED);
                    super.paintComponent(g);
                    return;
                }
                Graphics2D g2 = smooth(g);
                int down = getModel().isPressed() ? 2 : 0;
                int h = getHeight() - 3;
                Color base = primary ? ACCENT : Boolean.TRUE.equals(getClientProperty("active")) ? HEADER : SURFACE;
                Color over = primary ? new Color(0x6D5CE0) : HEADER;
                g2.setColor(new Color(0x14663F22, true));
                g2.fillRoundRect(0, 3, getWidth(), h, h, h);
                g2.setColor(isEnabled() ? mix(base, over, glow) : LINE);
                if (primary && isEnabled()) {
                    g2.setPaint(new GradientPaint(0, 0, mix(new Color(0x2FB8C6), CYAN, glow), getWidth(), 0, new Color(0xA56BF5)));
                }
                g2.fillRoundRect(0, down, getWidth(), h, h, h);
                if (hasFocus()) {
                    g2.setColor(ACCENT);
                    g2.drawRoundRect(0, down, getWidth() - 1, h - 1, h, h);
                }
                g2.dispose();
                setForeground(!isEnabled() ? MUTED : primary ? Color.WHITE : TEXT);
                g.translate(0, down - 1);
                super.paintComponent(g);
                g.translate(0, 1 - down);
            }
        };
        b.setUI(new javax.swing.plaf.basic.BasicButtonUI() {
            // Mặc định nút bị khóa vẽ chữ đổ bóng, nhìn như chữ bị nhòe.
            @Override protected void paintText(Graphics g, AbstractButton button, Rectangle r, String text) {
                Graphics2D g2 = smooth(g);
                g2.setColor(button.getForeground());
                g2.setFont(button.getFont());
                g2.drawString(text, r.x, r.y + g2.getFontMetrics().getAscent());
                g2.dispose();
            }
        });
        b.setOpaque(false);
        b.setRolloverEnabled(true);
        b.setFont(font(Font.BOLD, 13));
        b.setBorder(new EmptyBorder(10, 20, 12, 20));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private static Color mix(Color a, Color b, float k) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * k),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * k),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * k));
    }

    /** Thẻ trắng bo tròn, có bóng mờ. */
    static JPanel card(LayoutManager layout) {
        JPanel p = new JPanel(layout) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                g2.setColor(new Color(0x10663F22, true));
                g2.fillRoundRect(1, 4, getWidth() - 2, getHeight() - 4, 30, 30);
                g2.setColor(SURFACE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight() - 4, 30, 30);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(14, 18, 18, 18));
        return p;
    }

    /** Bảng tô sáng dòng đang rê chuột và có lời nhắn khi còn trống. */
    static JTable table(javax.swing.table.TableModel model) {
        JTable table = new JTable(model) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getRowCount() == 0) {
                    Graphics2D g2 = smooth(g);
                    g2.setColor(MUTED);
                    g2.setFont(font(Font.PLAIN, 15));
                    String text = "Chưa có tệp nào ở đây cả";
                    g2.drawString(text, (getWidth() - g2.getFontMetrics().stringWidth(text)) / 2, getHeight() / 2);
                    g2.dispose();
                }
            }
        };
        var mouse = new java.awt.event.MouseAdapter() {
            private void hover(int row) {
                table.putClientProperty("hover", row);
                table.repaint();
            }
            @Override public void mouseMoved(java.awt.event.MouseEvent e) { hover(table.rowAtPoint(e.getPoint())); }
            @Override public void mouseExited(java.awt.event.MouseEvent e) { hover(-1); }
        };
        table.addMouseListener(mouse);
        table.addMouseMotionListener(mouse);
        return table;
    }

    private static final Color MINT = new Color(0x5EF0D8), VIOLET = new Color(0xB45CFF);

    /** Thanh mảnh chuyển màu, có nút tròn phát sáng ở đầu. */
    static final class SoftProgress extends javax.swing.plaf.basic.BasicProgressBarUI {
        private static final int PAD = 12; // Chừa chỗ cho quầng sáng.

        @Override protected void paintDeterminate(Graphics g, JComponent c) {
            int width = (int) Math.round((c.getWidth() - 2 * PAD) * progressBar.getPercentComplete());
            paintBar(g, 0, width);
        }

        @Override protected void paintIndeterminate(Graphics g, JComponent c) {
            double phase = (System.currentTimeMillis() % 1600) / 1600.0;
            double swing = (1 - Math.cos(phase * 2 * Math.PI)) / 2;
            int track = c.getWidth() - 2 * PAD;
            paintBar(g, (int) (swing * (track - track / 4)), track / 4);
        }

        private void paintBar(Graphics g, int start, int width) {
            Graphics2D g2 = smooth(g);
            int w = progressBar.getWidth(), y = progressBar.getHeight() / 2;
            g2.setColor(LINE);
            g2.fillRoundRect(PAD, y - 4, w - 2 * PAD, 8, 8, 8);
            if (width > 0) {
                g2.setPaint(new GradientPaint(PAD, 0, MINT, w - PAD, 0, VIOLET));
                g2.fillRoundRect(PAD + start, y - 4, width, 8, 8, 8);
                int x = PAD + start + width;
                for (int r = 12; r >= 8; r -= 2) {
                    g2.setPaint(new Color(150, 130, 255, 35));
                    g2.fillOval(x - r, y - r, 2 * r, 2 * r);
                }
                g2.setPaint(new GradientPaint(x - 7, y - 7, MINT, x + 4, y + 7, VIOLET));
                g2.fillOval(x - 7, y - 7, 14, 14);
            }
            g2.dispose();
        }
    }

    /** Khung có viền chuyển màu phát sáng. */
    static JPanel glowCard(LayoutManager layout) {
        JPanel p = new JPanel(layout) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                int w = getWidth(), h = getHeight();
                g2.setPaint(new GradientPaint(0, 0, new Color(0x1C3344), w, 0, new Color(0x2B2250)));
                g2.fillRoundRect(3, 3, w - 7, h - 7, 26, 26);
                for (int i = 3; i >= 0; i--) {
                    int alpha = i == 0 ? 255 : 55 - i * 12;
                    g2.setPaint(new GradientPaint(0, 0, new Color(94, 240, 216, alpha), w, 0, new Color(180, 92, 255, alpha)));
                    g2.setStroke(new BasicStroke(1.5f + i * 2));
                    g2.drawRoundRect(3, 3, w - 7, h - 7, 26, 26);
                }
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(14, 14, 14, 14));
        return p;
    }

    /** Biểu tượng nét mảnh: "check", "ban", "terminal", "plug". */
    static Icon glyph(String kind) {
        return new Icon() {
            @Override public int getIconWidth() { return 18; }
            @Override public int getIconHeight() { return 18; }
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = smooth(g);
                g2.translate(x, y);
                g2.setColor(c instanceof JButton ? c.getForeground() : MUTED);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                switch (kind) {
                    case "check" -> g2.drawPolyline(new int[] {3, 7, 15}, new int[] {10, 14, 4}, 3);
                    case "ban" -> {
                        g2.drawOval(2, 2, 14, 14);
                        g2.drawLine(4, 4, 14, 14);
                    }
                    case "terminal" -> {
                        g2.drawRoundRect(1, 2, 16, 14, 4, 4);
                        g2.drawPolyline(new int[] {5, 8, 5}, new int[] {6, 9, 12}, 3);
                        g2.drawLine(10, 12, 13, 12);
                    }
                    default -> {
                        g2.drawLine(1, 17, 5, 13);
                        g2.drawPolygon(new int[] {4, 9, 14, 9}, new int[] {10, 5, 10, 15}, 4);
                        g2.drawLine(11, 7, 14, 4);
                        g2.drawLine(13, 9, 16, 6);
                    }
                }
                g2.dispose();
            }
        };
    }

    /** Khung kính: nền chuyển màu nhẹ, viền mảnh. */
    static JPanel glassCard(LayoutManager layout) {
        JPanel p = new JPanel(layout) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                g2.setPaint(new GradientPaint(0, 0, new Color(0x233243), getWidth(), getHeight(), new Color(0x292A46)));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 24, 24);
                g2.setColor(new Color(0x45536B));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 24, 24);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(12, 20, 12, 16));
        return p;
    }

    /** Ô nhập bo góc có biểu tượng bên trái. */
    static JPanel field(JTextField input, String glyph, String title) {
        JPanel box = new JPanel(new BorderLayout(8, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                g2.setColor(BG);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.setColor(input.hasFocus() ? ACCENT : LINE);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
            }
        };
        box.setOpaque(false);
        box.setBorder(new EmptyBorder(7, 10, 7, 10));
        input.setOpaque(false);
        input.setBorder(null);
        input.setFont(font(Font.PLAIN, 14));
        input.setForeground(TEXT);
        input.setCaretColor(TEXT);
        input.setDisabledTextColor(TEXT);
        box.add(new JLabel(glyph(glyph)), BorderLayout.WEST);
        box.add(input);
        JLabel caption = new JLabel(title);
        caption.setFont(font(Font.BOLD, 11));
        caption.setForeground(MUTED);
        JPanel column = new JPanel(new BorderLayout(0, 4));
        column.setOpaque(false);
        column.add(caption, BorderLayout.NORTH);
        column.add(box);
        return column;
    }

    /** Dấu tích tròn màu xanh. */
    static final Icon CHECK = new Icon() {
        @Override public int getIconWidth() { return 18; }
        @Override public int getIconHeight() { return 18; }
        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = smooth(g);
            g2.setColor(GREEN);
            g2.fillOval(x, y, 18, 18);
            g2.setColor(SURFACE);
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawPolyline(new int[] {x + 5, x + 8, x + 13}, new int[] {y + 9, y + 12, y + 6}, 3);
            g2.dispose();
        }
    };

    /** Nhãn trạng thái có chấm tròn "thở" khi đang kết nối. */
    static final class StatusDot extends JLabel {
        private final Timer pulse = new Timer(40, e -> repaint());

        StatusDot() {
            setBorder(new EmptyBorder(8, 34, 8, 16));
        }

        @Override public void addNotify() {
            super.addNotify();
            pulse.start();
        }

        @Override public void removeNotify() {
            pulse.stop();
            super.removeNotify();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            int h = getHeight(), y = h / 2;
            g2.setColor(SURFACE);
            g2.fillRoundRect(0, 0, getWidth(), h, h, h);
            boolean online = GREEN.equals(getForeground());
            if (online) {
                double k = (System.currentTimeMillis() % 1800) / 1800.0;
                int r = 4 + (int) (6 * k);
                g2.setColor(new Color(74, 222, 154, (int) (110 * (1 - k))));
                g2.fillOval(19 - r, y - r, 2 * r, 2 * r);
            }
            g2.setColor(getForeground());
            g2.fillOval(15, y - 4, 8, 8);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    static void style(JTable table) {
        table.setRowHeight(44);
        table.setFont(font(Font.PLAIN, 14));
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setDefaultRenderer(Object.class, new Cell(false));
        table.getColumnModel().getColumn(1).setCellRenderer(new Cell(false));
        table.getTableHeader().setDefaultRenderer(new Cell(true));
        table.getTableHeader().setPreferredSize(new Dimension(0, 36));
    }

    private static final class Cell extends DefaultTableCellRenderer {
        private final boolean header;

        Cell(boolean header) {
            this.header = header;
        }

        @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, value, selected, false, row, column);
            setBorder(new EmptyBorder(0, 14, 0, 14));
            setFont(font(header ? Font.BOLD : Font.PLAIN, header ? 12 : 14));
            setForeground(header || column == 1 ? MUTED : TEXT);
            setBackground(header ? SURFACE : selected ? HEADER : Integer.valueOf(row).equals(t.getClientProperty("hover")) ? LINE : SURFACE);
            boolean name = !header && t.convertColumnIndexToModel(column) == 0;
            setIcon(name ? badge(String.valueOf(value)) : null);
            setIconTextGap(12);
            return this;
        }
    }

    /** Nhãn màu ghi phần mở rộng của tệp. */
    private static Icon badge(String name) {
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "?" : name.substring(dot + 1).toUpperCase(java.util.Locale.ROOT);
        String label = ext.length() > 4 ? ext.substring(0, 4) : ext;
        Color color = switch (label) {
            case "DOC", "DOCX", "TXT" -> new Color(0x6C93B8);
            case "PDF" -> new Color(0xD9736B);
            case "XLS", "XLSX", "CSV" -> new Color(0x6FA584);
            case "JPG", "JPEG", "PNG", "GIF" -> new Color(0xA98BC0);
            case "ZIP", "RAR", "7Z" -> new Color(0xD9A24E);
            default -> MUTED;
        };
        return new Icon() {
            @Override public int getIconWidth() { return 40; }
            @Override public int getIconHeight() { return 22; }
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = smooth(g);
                g2.setColor(color);
                g2.fillRoundRect(x, y, 40, 22, 8, 8);
                g2.setColor(Color.WHITE);
                g2.setFont(font(Font.BOLD, 10));
                g2.drawString(label, x + (40 - g2.getFontMetrics().stringWidth(label)) / 2, y + 15);
                g2.dispose();
            }
        };
    }

    static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g2;
    }
}
