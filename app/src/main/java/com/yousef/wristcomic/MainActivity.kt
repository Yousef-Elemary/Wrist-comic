package com.yousef.wristcomic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var page by rememberSaveable { mutableStateOf("") }
            val vm: MainViewModel = viewModel()
            val state by vm.state.collectAsState()
            BackHandler(page != "") { page = if (page == "Menu") "" else "Menu" }
            if (page == "") Box(Modifier.fillMaxSize()) {
                ComicApp()
                Button({ page = "Menu" }, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp)) { Text("Menu") }
            } else if (page == PAGES[0]) LogScreen { page = "Menu" }
            else Column(Modifier.fillMaxSize().background(Color(0xFFFFF6D8)).systemBarsPadding()
                .verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (page == "Menu") {
                    Panel("Back to the comic") { page = "" }
                    PAGES.forEach { p -> Panel(p) { page = p } }
                } else {
                    Panel("Back to menu") { page = "Menu" }
                    Panel(page.uppercase())
                    val s = state
                    if (s is UiState.Ready) Page(page, s.report)
                    else {
                        LaunchedEffect(Unit) { vm.refresh() }
                        Panel("No watch data loaded", "Open the comic and grant Health Connect access.")
                    }
                }
            }
        }
    }
}
