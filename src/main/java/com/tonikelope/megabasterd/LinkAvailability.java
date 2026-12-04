package com.tonikelope.megabasterd;

import java.awt.Color;
import java.awt.Component;
import java.util.Map;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

final class LinkAvailability {
    private static final String HANDLE = "([A-Za-z0-9_-]{8})";
    private static final String BASE = "(?i:https?://mega(?:\\.co)?\\.nz)/#";
    private static final Pattern FILE = Pattern.compile(BASE + "!" + HANDLE + "![A-Za-z0-9_-]{43}");
    private static final Pattern FOLDER = Pattern.compile(BASE + "F!" + HANDLE + "(?:@" + HANDLE + ")?!([A-Za-z0-9_-]{22})");
    private static final Pattern CHILD = Pattern.compile(BASE + "F\\*" + HANDLE + "!" + HANDLE + "!([A-Za-z0-9_-]{22})");
    private static final String PENDING = "\u2026", YES = "\u2713", NO = "\u2717", UNKNOWN = "?";

    private final JTextArea input;
    private final DefaultListModel<String> marks = new DefaultListModel<>();
    private final Timer delay;
    private SwingWorker<Void, Integer> worker;

    LinkAvailability(JTextArea input, JScrollPane scroll) {
        this.input = input;
        JList<String> gutter = new JList<>(marks);
        gutter.setFocusable(false);
        gutter.setBackground(input.getBackground());
        gutter.setFont(input.getFont());
        gutter.setFixedCellHeight(input.getFontMetrics(input.getFont()).getHeight());
        gutter.setFixedCellWidth(gutter.getFixedCellHeight() + 8);
        gutter.setBorder(BorderFactory.createEmptyBorder(input.getInsets().top, 0, 0, 0));
        gutter.setToolTipText("Link checker: checking (\u2026), available (\u2713), invalid or unavailable (\u2717), unverified (?)");
        gutter.getAccessibleContext().setAccessibleName("Link availability");
        gutter.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, false, false);
                setHorizontalAlignment(CENTER);
                if (YES.equals(value)) setForeground(new Color(0, 135, 65));
                if (NO.equals(value)) setForeground(new Color(205, 65, 65));
                return this;
            }
        });
        scroll.setRowHeaderView(gutter);
        delay = new Timer(450, event -> checkLines());
        delay.setRepeats(false);
        input.getDocument().addDocumentListener(new DocumentListener() {
            public void changedUpdate(DocumentEvent e) { refresh(); }
            public void insertUpdate(DocumentEvent e) { refresh(); }
            public void removeUpdate(DocumentEvent e) { refresh(); }
        });
        refresh();
    }

    void stop() {
        delay.stop();
        if (worker != null) worker.cancel(true);
    }

    private void refresh() {
        stop();
        marks.clear();
        for (String line : input.getText().split("\\n", -1)) {
            marks.addElement(line.trim().isEmpty() ? "" : PENDING);
        }
        delay.restart();
    }

    private void checkLines() {
        final String[] lines = input.getText().split("\\n", -1);
        worker = new SwingWorker<Void, Integer>() {
            final String[] results = new String[lines.length];
            @Override protected Void doInBackground() {
                for (int i = 0; i < lines.length && !isCancelled(); i++) {
                    String line = lines[i].trim();
                    if (line.isEmpty()) continue;
                    results[i] = check(line);
                    publish(i);
                }
                return null;
            }
            @Override protected void process(List<Integer> rows) {
                if (!isCancelled()) for (int row : rows) marks.set(row, results[row]);
            }
        };
        worker.execute();
    }

    private static String check(String line) {
        String link = MiscTools.newMegaLinks2Legacy(line).trim();
        try {
            if (FILE.matcher(link).matches()) return new MegaAPI().getMegaFileMetadata(link) != null ? YES : NO;
            Matcher folder = FOLDER.matcher(link);
            Matcher child = CHILD.matcher(link);
            String id, key, target;
            if (folder.matches()) {
                id = folder.group(1); target = folder.group(2); key = folder.group(3);
            } else if (child.matches()) {
                id = child.group(2); target = child.group(1); key = child.group(3);
            } else {
                return link.matches(BASE + "(?:!|F[!*]).*") ? NO : UNKNOWN;
            }
            Map<String, Object> nodes = new MegaAPI().getFolderNodes(id, key, null, false);
            if (nodes == null || nodes.isEmpty()) return UNKNOWN;
            return target == null || nodes.containsKey(target) ? YES : NO;
        } catch (MegaAPIException ex) {
            return ex.getCode() == -9 || ex.getCode() == -14 || ex.getCode() == -16 ? NO : UNKNOWN;
        } catch (Exception ex) {
            return UNKNOWN;
        }
    }
}
