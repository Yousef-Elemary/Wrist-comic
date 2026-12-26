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
            var page by rememberSaveable { mutableStateOf("") }
            val vm: MainViewModel = viewModel()
            val state by vm.state.collectAsState()
            val origin = if (page == "+Judo") "Judo recovery" else "Trends + habits"
            BackHandler(page != "") { page = if (page.startsWith("+")) origin else "" }
            if (page == "") ComicApp(onOpen = { page = it })
            else if (page.startsWith("+")) LogScreen(page.drop(1)) { page = origin }
            else if (page == PAGES[0]) LogScreen { page = "" }
            else Column(Modifier.fillMaxSize().background(C.Surface).systemBarsPadding()
                .verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Panel("Back to the comic") { page = "" }
                    Panel(page.uppercase())
                    val s = state
                    if (s is UiState.Ready) Page(page, s.report) { page = it }
                    else {
                        LaunchedEffect(Unit) { vm.refresh() }
                        Panel("No watch data loaded", "Open the comic and grant Health Connect access.")
                    }
            }
        }
    }
}
