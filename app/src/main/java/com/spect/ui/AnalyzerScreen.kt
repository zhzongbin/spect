package com.spect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AnalyzerScreen(vm: SpectrumViewModel = viewModel()) {
    val frame by vm.frame.collectAsState()
    val noteMode by vm.noteMode.collectAsState()

    DisposableEffect(Unit) {
        vm.start()
        onDispose { vm.stop() }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val s = frame?.strongestNote
            Text(
                text = if (s != null) "%s · %.1f Hz".format(s.name, s.freqHz) else "—",
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = { vm.toggleMode() }) {
                Text(if (noteMode) "音高模式" else "频率模式")
            }
        }
        SpectrumChart(frame, noteMode, Modifier.fillMaxWidth().weight(1f))
        WaterfallChart(frame, noteMode, Modifier.fillMaxWidth().weight(1f))
    }
}
