package com.nitesh.projecthub

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.nitesh.projecthub.service.ProjectService
import com.nitesh.projecthub.ui.HubViewModel
import com.nitesh.projecthub.ui.ProjectHubApp
import org.springframework.boot.WebApplicationType
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.builder.SpringApplicationBuilder

@SpringBootApplication
class ProjectHubApplication

fun main(args: Array<String>) {
    System.setProperty("apple.awt.application.name", "Project Hub")

    val ctx = SpringApplicationBuilder(ProjectHubApplication::class.java)
        .web(WebApplicationType.NONE)
        .headless(false)
        .run(*args)

    val service = ctx.getBean(ProjectService::class.java)
    val vm = HubViewModel(service)

    application {
        val state = rememberWindowState(size = DpSize(1280.dp, 820.dp))
        Window(
            onCloseRequest = {
                ctx.close()
                exitApplication()
            },
            title = "Project Hub",
            state = state,
        ) {
            ProjectHubApp(vm)
        }
    }
}
