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
        C.load(this)
        setContent {
            var page by rememberSaveable { mutableStateOf("Today") }
            val vm: MainViewModel = viewModel()
            val state by vm.state.collectAsState()
            BackHandler(page != "Today") { page = "Today" }
            Column(Modifier.fillMaxSize().background(C.Surface)) {
            Box(Modifier.weight(1f)) {
            if (page == "") ComicApp(onOpen = { page = it })
            else if (page == "Log + calendar") LogScreen { page = "Journal" }
            else Column(Modifier.fillMaxSize().background(C.Surface).systemBarsPadding()
                .verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    
                    val s = state
                    LaunchedEffect(Unit) { if (s !is UiState.Ready) vm.refresh() }
                    if (page in PAGES) Planner(page, (s as? UiState.Ready)?.report) { page = it }
                    else if (s is UiState.Ready) Page(page, s.report) { page = it }
                    else {
                        LaunchedEffect(Unit) { vm.refresh() }
                        Panel("No watch data loaded", "Open the comic and grant Health Connect access.")
                    }
            }
            }
            TabBar(page) { page = it }
            }
        }
    }
}
