package com.chorus.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chorus.app.ui.discover.ChorusViewModel
import com.chorus.app.ui.theme.ChorusMuted
import com.chorus.app.ui.theme.ChorusPink

/**
 * Layar pertama: user milih minimal 3 artis yang dia suka.
 *
 * Ini jawaban buat masalah "cold start" — Instagram tau selera lu karena
 * punya riwayat interaksi lu bertahun-tahun. Chorus di hari pertama gak punya
 * apa-apa, jadi kita tanya langsung. Setelah itu tinggal like/skip yang kerja.
 */
@Composable
fun OnboardingScreen(vm: ChorusViewModel) {
    val state by vm.onboarding.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(32.dp))
        Text(
            "Siapa yang lagi sering lu dengerin?",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Pilih minimal 3 artis. Ini cuma titik awal — feed-nya bakal nyesuain sendiri dari lagu yang lu suka dan lu skip.",
            style = MaterialTheme.typography.bodyMedium,
            color = ChorusMuted,
        )

        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = state.query,
            onValueChange = vm::onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Cari artis") },
            singleLine = true,
        )

        if (state.selected.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Dipilih: " + state.selected.joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = ChorusPink,
            )
        }

        Spacer(Modifier.height(12.dp))

        if (state.searching) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(16.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.results, key = { it }) { artist ->
                val picked = artist in state.selected
                Card(
                    onClick = { vm.toggleArtist(artist) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (picked) ChorusPink else MaterialTheme.colorScheme.surface
                    ),
                ) {
                    Text(
                        artist,
                        modifier = Modifier.padding(16.dp),
                        fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }

        Button(
            onClick = vm::finishOnboarding,
            enabled = state.canContinue,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ChorusPink),
        ) {
            Text(if (state.canContinue) "Mulai dengerin" else "Pilih ${3 - state.selected.size} lagi")
        }
    }
}
