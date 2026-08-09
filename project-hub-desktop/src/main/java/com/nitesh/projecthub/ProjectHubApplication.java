package com.nitesh.projecthub;

import com.nitesh.projecthub.ui.MainFrame;
import com.nitesh.projecthub.ui.theme.ThemeManager;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.swing.SwingUtilities;

@SpringBootApplication
public class ProjectHubApplication {

    public static void main(String[] args) {
        System.setProperty("apple.awt.application.name", "Project Hub");
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("flatlaf.useWindowDecorations", "true");
        System.setProperty("flatlaf.uiScale.enabled", "true");

        // FlatLaf IntelliJ Dark (Darcula) by default — or saved Light preference
        ThemeManager.applySaved();

        ConfigurableApplicationContext ctx = new SpringApplicationBuilder(ProjectHubApplication.class)
                .headless(false)
                .web(WebApplicationType.NONE)
                .run(args);

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = ctx.getBean(MainFrame.class);
            frame.setVisible(true);
        });
    }
}
