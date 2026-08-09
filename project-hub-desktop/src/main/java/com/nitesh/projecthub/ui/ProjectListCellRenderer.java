package com.nitesh.projecthub.ui;

import com.nitesh.projecthub.model.ProjectInfo;
import com.nitesh.projecthub.ui.theme.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListCellRenderer;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;

/** Compact sidebar row: name + branch badge only (no action buttons). */
public class ProjectListCellRenderer extends JPanel implements ListCellRenderer<ProjectInfo> {

    private final JLabel name = new JLabel();
    private final JLabel badge = new JLabel();

    public ProjectListCellRenderer() {
        setLayout(new BorderLayout(8, 2));
        setBorder(new EmptyBorder(10, 14, 10, 12));
        setOpaque(true);

        name.setFont(name.getFont().deriveFont(Font.BOLD, 13f));
        badge.setFont(badge.getFont().deriveFont(Font.PLAIN, 11f));
        badge.setBorder(new EmptyBorder(2, 0, 0, 0));

        JPanel text = new JPanel(new BorderLayout(0, 2));
        text.setOpaque(false);
        text.add(name, BorderLayout.NORTH);
        text.add(badge, BorderLayout.SOUTH);
        add(text, BorderLayout.CENTER);
        setPreferredSize(new Dimension(200, 48));
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends ProjectInfo> list, ProjectInfo value,
                                                  int index, boolean isSelected, boolean cellHasFocus) {
        Color text = ThemeManager.c("hub.text", Color.WHITE);
        Color muted = ThemeManager.c("hub.muted", Color.GRAY);
        Color panel = ThemeManager.c("hub.panel", list.getBackground());
        Color selection = ThemeManager.c("hub.selection", list.getSelectionBackground());
        Color accent = ThemeManager.accent();
        Color border = ThemeManager.c("hub.border", Color.GRAY);

        if (value != null) {
            name.setText(value.name());
            if (value.git()) {
                String b = value.branch() != null ? value.branch() : "git";
                badge.setText(b);
            } else {
                badge.setText("local");
            }
        }

        name.setForeground(text);
        badge.setForeground(muted);

        if (isSelected) {
            setBackground(selection);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 3, 0, 0, accent),
                    new EmptyBorder(10, 11, 10, 12)));
        } else {
            setBackground(panel);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, border),
                    new EmptyBorder(10, 14, 10, 12)));
        }
        return this;
    }
}
