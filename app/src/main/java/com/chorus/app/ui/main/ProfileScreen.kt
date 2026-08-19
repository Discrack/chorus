package com.chorus.app.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chorus.app.ui.discover.ChorusViewModel
import com.chorus.app.ui.theme.ChorusMuted
import com.chorus.app.ui.theme.ChorusPink
import com.chorus.app.ui.theme.ChorusSurface

/**
 * Profil masih lokal — belum ada login. Ini kerangkanya, dan nanti halaman
 * inilah yang tumbuh jadi halaman portofolio buat orang musik (DJ, produser,
 * penulis lagu) yang ada di konsep awal Chorus.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(vm: ChorusViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    var nameDraft by remember(profile.displayName) { mutableStateOf(profile.displayName) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ChorusPink.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Person,
                    contentDescription = null,
                    tint = ChorusPink,
                    modifier = Modifier.size(38.dp),
                )
            }
            Spacer(Modifier.size(16.dp))
            Column {
                Text(
                    profile.displayName.ifBlank { "Belum ada nama" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text("Akun lokal — belum disinkronin", color = ChorusMuted)
            }
        }

        Spacer(Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Lagu didenger", profile.songsHeard.toString(), Modifier.weight(1f))
            StatCard("Playlist", profile.playlistCount.toString(), Modifier.weight(1f))
        }

        Spacer(Modifier.height(24.dp))

        Text("Nama tampilan", color = ChorusMuted, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = nameDraft,
            onValueChange = { nameDraft = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Nama lu") },
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { vm.setDisplayName(nameDraft) }) { Text("Simpan") }

        Spacer(Modifier.height(28.dp))

        Text("Selera awal lu", color = ChorusMuted, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        if (profile.seedArtists.isEmpty()) {
            Text("Belum ada.", color = ChorusMuted)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                profile.seedArtists.forEach { artist ->
                    Box(
                        Modifier
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(ChorusSurface)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(artist, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = vm::restartOnboarding) { Text("Atur ulang selera") }

        Spacer(Modifier.height(28.dp))
        Text(
            "Semua data di atas masih disimpen di HP ini doang. Begitu Supabase " +
                "nyambung, profil, playlist, dan riwayat lu bakal ikut pindah " +
                "kalau ganti HP.",
            style = MaterialTheme.typography.bodySmall,
            color = ChorusMuted,
        )

        Spacer(Modifier.height(32.dp))
        BottomSpacer()
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ChorusSurface)
            .padding(16.dp)
    ) {
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = ChorusPink,
        )
        Text(label, color = ChorusMuted, style = MaterialTheme.typography.bodySmall)
    }
}
