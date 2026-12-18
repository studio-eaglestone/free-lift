package com.studioeaglestone.freelift

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.i18n.AppStrings
import com.studioeaglestone.freelift.i18n.LanguageRepository
import com.studioeaglestone.freelift.ui.theme.FreeLiftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = LanguageRepository(applicationContext)
        setContent {
            FreeLiftTheme {
                FreeLiftApp(repository)
            }
        }
    }
}

private enum class Screen { Home, Settings }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FreeLiftApp(repository: LanguageRepository) {
    val packs = remember { repository.packs }
    var locale by rememberSaveable { mutableStateOf(repository.initialLocale()) }
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    val strings = remember(locale) { repository.stringsFor(locale) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(strings[if (screen == Screen.Home) "app_name" else "settings.title"])
                },
                navigationIcon = {
                    if (screen == Screen.Settings) {
                        TextButton(onClick = { screen = Screen.Home }) {
                            Text("← ${strings["common.back"]}")
                        }
                    }
                },
                actions = {
                    if (screen == Screen.Home) {
                        TextButton(onClick = { screen = Screen.Settings }) {
                            Text(strings["nav.settings"])
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        when (screen) {
            Screen.Home -> HomeScreen(
                strings = strings,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )

            Screen.Settings -> SettingsScreen(
                strings = strings,
                packs = packs,
                currentLocale = locale,
                onSelectLocale = { code ->
                    if (code != locale) {
                        locale = code
                        repository.saveLocale(code)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }
    }
}

@Composable
private fun HomeScreen(strings: AppStrings, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = strings["app_name"],
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(16.dp))
        Card {
            Text(
                text = strings["home.tagline"],
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = {}) {
            Text(strings["workout.start"])
        }
    }
}

@Composable
private fun SettingsScreen(
    strings: AppStrings,
    packs: Map<String, com.studioeaglestone.freelift.i18n.LanguagePack>,
    currentLocale: String,
    onSelectLocale: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(16.dp)) {
        Text(
            text = strings["settings.language"],
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = strings["settings.language_description"],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        HorizontalDivider()
        packs.values.sortedBy { it.locale }.forEach { pack ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = pack.locale == currentLocale,
                        onClick = { onSelectLocale(pack.locale) },
                        role = Role.RadioButton,
                    )
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = pack.locale == currentLocale,
                    onClick = null,
                )
                Text(
                    text = pack.name,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}
