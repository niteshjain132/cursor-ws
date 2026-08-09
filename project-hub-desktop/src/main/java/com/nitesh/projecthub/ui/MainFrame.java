package com.nitesh.projecthub.ui;

import com.nitesh.projecthub.model.GitStatus;
import com.nitesh.projecthub.model.ProjectDetail;
import com.nitesh.projecthub.model.ProjectInfo;
import com.nitesh.projecthub.service.ProjectService;
import com.nitesh.projecthub.ui.theme.ThemeManager;
import net.miginfocom.swing.MigLayout;
import org.springframework.stereotype.Component;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Layout: narrow project rail (name + branch only) | main workspace (hero actions + overview + git).
 * Open / Reveal live in the hero — never cramped into the sidebar.
 */
@Component
public class MainFrame extends JFrame {

    private final ProjectService projects;

    private final DefaultListModel<ProjectInfo> listModel = new DefaultListModel<>();
    private final JList<ProjectInfo> projectList = new JList<>(listModel);
    private final JTextField filterField = new JTextField();
    private final JComboBox<String> branchCombo = new JComboBox<>();
    private final JLabel statusHint = new JLabel("Ready");
    private final JLabel rootLabel = new JLabel(" ");
    private final JLabel heroTitle = new JLabel("Select a project");
    private final JLabel heroMeta = new JLabel(" ");
    private final JButton openBtn = new JButton("Open in VS Code");
    private final JButton revealBtn = new JButton("Reveal in Finder");
    private final JButton themeBtn = new JButton();
    private final JTextArea metaArea = area(false);
    private final JTextArea readmeArea = area(true);
    private final JTextArea filesArea = area(false);
    private final JTextArea statusArea = area(false);
    private final JPanel branchPanel = new JPanel();
    private final JPanel shell = new JPanel(new BorderLayout());
    private final JPanel sidebar = new JPanel(new BorderLayout());
    private final JPanel hero = new JPanel();

    private List<ProjectInfo> allProjects = List.of();
    private String selectedName;
    private String currentBranch;
    private boolean suppressEvents;
    private final AtomicInteger gen = new AtomicInteger();

    public MainFrame(ProjectService projects) {
        super("Project Hub");
        this.projects = projects;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 700));
        setSize(1280, 820);
        setLocationRelativeTo(null);

        setContentPane(shell);
        shell.add(buildTopBar(), BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildSidebar(), buildMain());
        split.setDividerSize(1);
        split.setDividerLocation(260);
        split.setResizeWeight(0);
        split.setBorder(null);
        shell.add(split, BorderLayout.CENTER);
        shell.add(buildFooter(), BorderLayout.SOUTH);

        wire();
        paintChrome();
        updateThemeButton();
        refreshProjects();
    }

    private static JTextArea area(boolean wrap) {
        JTextArea a = new JTextArea();
        a.setEditable(false);
        a.setLineWrap(wrap);
        a.setWrapStyleWord(wrap);
        a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        a.setBorder(new EmptyBorder(12, 14, 12, 14));
        return a;
    }

    private JComponent buildTopBar() {
        JPanel bar = new JPanel(new MigLayout("insets 12 18 12 18, fillx", "[grow][]", "[]"));
        JLabel brand = new JLabel("Project Hub");
        brand.setFont(brand.getFont().deriveFont(Font.BOLD, 18f));
        brand.setForeground(ThemeManager.accent());

        JPanel right = new JPanel(new MigLayout("insets 0, gapx 10"));
        right.setOpaque(false);
        statusHint.setFont(statusHint.getFont().deriveFont(12f));
        right.add(statusHint);
        themeBtn.addActionListener(e -> toggleTheme());
        right.add(themeBtn);
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> refreshProjects());
        right.add(refresh);

        bar.add(brand, "growx");
        bar.add(right, "right");
        return bar;
    }

    private JComponent buildSidebar() {
        sidebar.setPreferredSize(new Dimension(260, 100));
        sidebar.setLayout(new MigLayout("insets 12 10 12 10, fill, wrap", "[grow]", "[][][grow]"));

        JLabel label = new JLabel("PROJECTS");
        label.setFont(label.getFont().deriveFont(Font.BOLD, 11f));

        filterField.putClientProperty("JTextField.placeholderText", "Filter…");
        filterField.getDocument().addDocumentListener(new Doc(this::rebuildList));

        projectList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        projectList.setCellRenderer(new ProjectListCellRenderer());
        projectList.setFixedCellHeight(48);
        JScrollPane scroll = new JScrollPane(projectList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        JLabel hint = new JLabel("<html><div style='color:gray;font-size:10px'>Double-click to open in VS Code</div></html>");

        sidebar.add(label, "growx");
        sidebar.add(filterField, "growx, gaptop 8");
        sidebar.add(scroll, "grow, gaptop 10");
        sidebar.add(hint, "growx, gaptop 8");
        return sidebar;
    }

    private JComponent buildMain() {
        JPanel main = new JPanel(new BorderLayout(0, 0));
        main.setBorder(new EmptyBorder(0, 0, 0, 0));
        main.add(buildHero(), BorderLayout.NORTH);
        main.add(buildWorkspace(), BorderLayout.CENTER);
        return main;
    }

    private JComponent buildHero() {
        hero.setLayout(new MigLayout("insets 20 24 18 24, fillx", "[grow][]", "[]8[]"));
        heroTitle.setFont(heroTitle.getFont().deriveFont(Font.BOLD, 22f));
        heroMeta.setFont(heroMeta.getFont().deriveFont(12.5f));

        openBtn.setFont(openBtn.getFont().deriveFont(Font.BOLD, 13f));
        openBtn.setPreferredSize(new Dimension(160, 38));
        revealBtn.setPreferredSize(new Dimension(150, 38));
        openBtn.addActionListener(e -> openSelected());
        revealBtn.addActionListener(e -> revealSelected());

        JPanel actions = new JPanel(new MigLayout("insets 0, gapx 8"));
        actions.setOpaque(false);
        actions.add(openBtn);
        actions.add(revealBtn);
        actions.add(mutedLabel("Branch"));
        branchCombo.setPreferredSize(new Dimension(160, 36));
        actions.add(branchCombo);

        hero.add(heroTitle, "growx");
        hero.add(actions, "right, spany 2, top");
        hero.add(heroMeta, "growx");
        return hero;
    }

    private JLabel mutedLabel(String t) {
        JLabel l = new JLabel(t);
        l.setForeground(ThemeManager.c("hub.muted", Color.GRAY));
        return l;
    }

    private JComponent buildWorkspace() {
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        split.setDividerSize(8);
        split.setResizeWeight(0.62);
        split.setBorder(new EmptyBorder(0, 16, 16, 16));
        split.setLeftComponent(card("Overview", buildOverviewBody()));
        split.setRightComponent(card("Git", buildGitBody()));
        split.setDividerLocation(720);
        return split;
    }

    private JComponent buildOverviewBody() {
        JPanel p = new JPanel(new MigLayout("insets 0, fill, wrap, gapy 12", "[grow]", "[100!][grow][120!]"));
        p.setOpaque(false);
        p.add(section("Details", metaArea), "grow");
        p.add(section("README", readmeArea), "grow");
        p.add(section("Files", filesArea), "grow");
        return p;
    }

    private JComponent buildGitBody() {
        JPanel p = new JPanel(new MigLayout("insets 0, fill, wrap, gapy 12", "[grow]", "[][grow][140!]"));
        p.setOpaque(false);

        JPanel actions = new JPanel(new MigLayout("insets 0, fillx, gap 8", "[grow][grow]", "[]"));
        actions.setOpaque(false);
        JButton fetch = new JButton("Fetch");
        fetch.addActionListener(e -> fetchSelected());
        JButton open = new JButton("Open");
        open.addActionListener(e -> openSelected());
        actions.add(fetch, "growx");
        actions.add(open, "growx");
        p.add(actions, "growx");

        branchPanel.setLayout(new MigLayout("insets 6, fillx, wrap, gapy 4", "[grow]"));
        JScrollPane bs = new JScrollPane(branchPanel);
        bs.setBorder(BorderFactory.createEmptyBorder());
        p.add(section("Branches", bs), "grow");
        p.add(section("Status", statusArea), "grow");
        return p;
    }

    private JPanel card(String title, JComponent body) {
        JPanel card = new JPanel(new MigLayout("insets 16, fill, wrap", "[grow]", "[][grow]"));
        JLabel t = new JLabel(title.toUpperCase());
        t.setFont(t.getFont().deriveFont(Font.BOLD, 11f));
        t.setForeground(ThemeManager.c("hub.muted", Color.GRAY));
        card.add(t, "growx");
        card.add(body, "grow, gaptop 8");
        return card;
    }

    private JComponent section(String title, JComponent content) {
        JPanel p = new JPanel(new MigLayout("insets 0, fill, wrap", "[grow]", "[][grow]"));
        p.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setFont(t.getFont().deriveFont(Font.BOLD, 11f));
        t.setForeground(ThemeManager.c("hub.muted", Color.GRAY));
        p.add(t, "growx");
        if (!(content instanceof JScrollPane)) {
            JScrollPane sc = new JScrollPane(content);
            sc.setBorder(BorderFactory.createLineBorder(ThemeManager.c("hub.border", Color.GRAY)));
            p.add(sc, "grow");
        } else {
            p.add(content, "grow");
        }
        return p;
    }

    private JComponent buildFooter() {
        rootLabel.setBorder(new EmptyBorder(8, 18, 8, 18));
        rootLabel.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        return rootLabel;
    }

    private void wire() {
        projectList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            ProjectInfo p = projectList.getSelectedValue();
            if (p != null) loadProject(p.name());
        });
        projectList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    ProjectInfo p = projectList.getSelectedValue();
                    if (p != null) {
                        selectedName = p.name();
                        openSelected();
                    }
                }
            }
        });
        branchCombo.addActionListener(e -> {
            if (suppressEvents) return;
            Object v = branchCombo.getSelectedItem();
            if (v instanceof String b) checkoutBranch(b);
        });
    }

    private void paintChrome() {
        Color surface = ThemeManager.c("hub.surface", Color.DARK_GRAY);
        Color panel = ThemeManager.c("hub.panel", Color.DARK_GRAY);
        Color card = ThemeManager.c("hub.card", Color.DARK_GRAY);
        Color border = ThemeManager.c("hub.border", Color.GRAY);
        Color text = ThemeManager.c("hub.text", Color.WHITE);
        Color muted = ThemeManager.c("hub.muted", Color.GRAY);
        Color accent = ThemeManager.accent();

        shell.setBackground(surface);
        sidebar.setBackground(panel);
        sidebar.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, border));
        hero.setBackground(surface);
        hero.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, border));
        heroTitle.setForeground(text);
        heroMeta.setForeground(muted);
        statusHint.setForeground(muted);
        rootLabel.setForeground(muted);
        rootLabel.setBackground(panel);
        rootLabel.setOpaque(true);
        projectList.setBackground(panel);
        branchPanel.setBackground(card);

        styleArea(metaArea, card, text);
        styleArea(readmeArea, card, text);
        styleArea(filesArea, card, text);
        styleArea(statusArea, card, text);

        stylePrimary(openBtn, accent);
        revealBtn.setForeground(text);

        if (shell.getComponentCount() > 0 && shell.getComponent(0) instanceof JPanel top) {
            top.setBackground(panel);
            top.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, border));
        }

        // Restyle cards in workspace
        SwingUtilities.invokeLater(() -> restyleCards(shell, card, border, muted));
        repaint();
    }

    private void restyleCards(java.awt.Container c, Color card, Color border, Color muted) {
        for (var comp : c.getComponents()) {
            if (comp instanceof JPanel p && p.getLayout() instanceof MigLayout) {
                // soft card look for overview/git panels with insets 16
                if (p.getBorder() == null || p.getComponentCount() >= 1) {
                    String name = p.getClass().getName();
                }
            }
            if (comp instanceof JPanel panel) {
                // Apply card background to known workspace cards via parent split
                if (panel.getParent() instanceof javax.swing.JSplitPane
                        || (panel.getParent() != null && panel.getParent().getParent() instanceof javax.swing.JSplitPane)) {
                    panel.setBackground(card);
                    panel.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(border),
                            new EmptyBorder(0, 0, 0, 0)));
                }
                restyleCards(panel, card, border, muted);
            } else if (comp instanceof java.awt.Container nested) {
                restyleCards(nested, card, border, muted);
            }
        }
    }

    private void styleArea(JTextArea a, Color bg, Color fg) {
        a.setBackground(bg);
        a.setForeground(fg);
        a.setCaretColor(fg);
    }

    private void stylePrimary(JButton b, Color accent) {
        b.setBackground(accent);
        b.setForeground(Color.WHITE);
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void updateThemeButton() {
        boolean dark = ThemeManager.current() == ThemeManager.Mode.DARK;
        themeBtn.setText(dark ? "☀  Light" : "☾  Dark");
    }

    private void toggleTheme() {
        ThemeManager.toggle();
        SwingUtilities.updateComponentTreeUI(this);
        projectList.setCellRenderer(new ProjectListCellRenderer());
        paintChrome();
        updateThemeButton();
        if (selectedName != null) {
            // refresh selection colors
            projectList.repaint();
        }
        revalidate();
        repaint();
    }

    private void setBusy(String m) {
        statusHint.setText(m);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    private void setReady() {
        statusHint.setText("Ready");
        setCursor(Cursor.getDefaultCursor());
    }

    private void refreshProjects() {
        int g = gen.incrementAndGet();
        setBusy("Scanning…");
        new SwingWorker<List<ProjectInfo>, Void>() {
            @Override
            protected List<ProjectInfo> doInBackground() throws Exception {
                return projects.listProjects();
            }

            @Override
            protected void done() {
                if (g != gen.get()) return;
                try {
                    allProjects = get();
                    rebuildList();
                    rootLabel.setText("root: " + projects.getRoot()
                            + "   ·   " + allProjects.size() + " projects"
                            + "   ·   " + (ThemeManager.current() == ThemeManager.Mode.DARK
                            ? "IntelliJ Dark" : "IntelliJ Light")
                            + "   ·   standalone");
                    if (selectedName == null && !allProjects.isEmpty()) {
                        selectInList(allProjects.get(0).name());
                    } else if (selectedName != null) {
                        selectInList(selectedName);
                    } else {
                        setReady();
                    }
                } catch (Exception ex) {
                    setReady();
                    error(ex);
                }
            }
        }.execute();
    }

    private void rebuildList() {
        String q = filterField.getText().trim().toLowerCase(Locale.ROOT);
        ProjectInfo keep = projectList.getSelectedValue();
        listModel.clear();
        for (ProjectInfo p : allProjects) {
            if (q.isEmpty() || p.name().toLowerCase(Locale.ROOT).contains(q)) {
                listModel.addElement(p);
            }
        }
        if (keep != null) {
            for (int i = 0; i < listModel.size(); i++) {
                if (listModel.get(i).name().equals(keep.name())) {
                    projectList.setSelectedIndex(i);
                    return;
                }
            }
        }
        if (selectedName != null) {
            for (int i = 0; i < listModel.size(); i++) {
                if (listModel.get(i).name().equals(selectedName)) {
                    projectList.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private void selectInList(String name) {
        for (int i = 0; i < listModel.size(); i++) {
            if (listModel.get(i).name().equals(name)) {
                projectList.setSelectedIndex(i);
                projectList.ensureIndexIsVisible(i);
                return;
            }
        }
        loadProject(name);
    }

    private void loadProject(String name) {
        selectedName = name;
        int g = gen.incrementAndGet();
        setBusy("Loading " + name + "…");
        heroTitle.setText(name);
        heroMeta.setText("Loading…");
        metaArea.setText("");
        readmeArea.setText("");
        filesArea.setText("");
        statusArea.setText("");
        branchPanel.removeAll();

        new SwingWorker<Object[], Void>() {
            @Override
            protected Object[] doInBackground() throws Exception {
                return new Object[]{projects.detail(name), projects.gitStatus(name)};
            }

            @Override
            protected void done() {
                if (g != gen.get()) return;
                try {
                    Object[] r = get();
                    show((ProjectDetail) r[0], (GitStatus) r[1]);
                    setReady();
                } catch (Exception ex) {
                    setReady();
                    error(ex);
                }
            }
        }.execute();
    }

    private void show(ProjectDetail detail, GitStatus git) {
        ProjectInfo info = detail.info();
        heroTitle.setText(info.name());
        String meta = info.path().toString();
        if (info.git()) {
            meta += "   ·   " + (info.branch() != null ? info.branch() : "git");
            if (info.dirty()) meta += "   ·   dirty";
        } else {
            meta += "   ·   local folder";
        }
        heroMeta.setText(meta);

        StringBuilder sb = new StringBuilder();
        sb.append("Path     ").append(info.path()).append('\n');
        sb.append("Git      ").append(info.git() ? "yes" : "no").append('\n');
        if (info.git()) {
            sb.append("Branch   ").append(dash(info.branch())).append('\n');
            sb.append("Dirty    ").append(info.dirty() ? "yes" : "no").append('\n');
            sb.append("Remote   ").append(dash(info.remoteUrl())).append('\n');
            sb.append("Commit   ").append(dash(info.lastCommit())).append('\n');
        }
        metaArea.setText(sb.toString());
        metaArea.setCaretPosition(0);
        readmeArea.setText(detail.readmeText() != null ? detail.readmeText() : "(no README)");
        readmeArea.setCaretPosition(0);
        filesArea.setText(detail.files().stream()
                .map(f -> (f.directory() ? "dir   " : "file  ") + f.name())
                .collect(Collectors.joining("\n")));
        filesArea.setCaretPosition(0);

        currentBranch = git.branch();
        suppressEvents = true;
        branchCombo.removeAllItems();
        branchPanel.removeAll();
        branchPanel.setLayout(new MigLayout("insets 6, fillx, wrap, gapy 4", "[grow]"));
        if (info.git()) {
            for (String b : git.branches()) {
                branchCombo.addItem(b);
                boolean on = b.equals(currentBranch);
                JButton chip = new JButton(on ? "●  " + b : "     " + b);
                chip.setHorizontalAlignment(SwingConstants.LEFT);
                if (on) {
                    chip.setEnabled(false);
                    chip.setBackground(ThemeManager.c("hub.selection", Color.GRAY));
                    chip.setOpaque(true);
                } else {
                    chip.addActionListener(e -> checkoutBranch(b));
                }
                branchPanel.add(chip, "growx");
            }
            if (currentBranch != null) branchCombo.setSelectedItem(currentBranch);
            statusArea.setText(git.clean() ? "✓  Working tree clean" : String.join("\n", git.files()));
        } else {
            statusArea.setText("Not a git repository.");
        }
        statusArea.setCaretPosition(0);
        suppressEvents = false;
        branchPanel.revalidate();
        branchPanel.repaint();
        setTitle("Project Hub — " + info.name());
        openBtn.setEnabled(true);
        revealBtn.setEnabled(true);
    }

    private void openSelected() {
        if (selectedName == null) return;
        try {
            projects.openInVsCode(selectedName);
            statusHint.setText("Opened " + selectedName);
        } catch (Exception ex) {
            error(ex);
        }
    }

    private void revealSelected() {
        if (selectedName == null) return;
        try {
            projects.revealInFinder(selectedName);
            statusHint.setText("Revealed " + selectedName);
        } catch (Exception ex) {
            error(ex);
        }
    }

    private void fetchSelected() {
        if (selectedName == null) return;
        setBusy("Fetching…");
        String name = selectedName;
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                projects.fetch(name);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    loadProject(name);
                } catch (Exception ex) {
                    setReady();
                    error(ex);
                }
            }
        }.execute();
    }

    private void checkoutBranch(String branch) {
        if (selectedName == null || branch == null || branch.equals(currentBranch)) return;
        setBusy("Switching to " + branch + "…");
        String name = selectedName;
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                projects.checkout(name, branch);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    currentBranch = branch;
                    refreshProjects();
                } catch (Exception ex) {
                    setReady();
                    error(ex);
                    loadProject(name);
                }
            }
        }.execute();
    }

    private void error(Exception ex) {
        Throwable t = ex;
        if (ex instanceof java.util.concurrent.ExecutionException && ex.getCause() != null) t = ex.getCause();
        JOptionPane.showMessageDialog(this, t.getMessage(), "Project Hub", JOptionPane.ERROR_MESSAGE);
    }

    private static String dash(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }

    private record Doc(Runnable r) implements javax.swing.event.DocumentListener {
        @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { r.run(); }
        @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { r.run(); }
        @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { r.run(); }
    }
}
