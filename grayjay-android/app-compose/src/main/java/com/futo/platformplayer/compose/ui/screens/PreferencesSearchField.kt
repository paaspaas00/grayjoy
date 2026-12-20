package com.futo.platformplayer.compose.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.futo.platformplayer.compose.R

@Composable
internal fun PreferencesSearchField(value: String, onValueChange: (String) -> Unit) =
    PreferencesSearchField(value, onValueChange, false, {}, { onValueChange("") })

@Composable
internal fun PreferencesSearchField(value: String, onValueChange: (String) -> Unit, active: Boolean, activate: () -> Unit, close: () -> Unit) {
    val focus = LocalFocusManager.current
    val requester = androidx.compose.runtime.remember { FocusRequester() }
    TextField(value, onValueChange,
        colors = TextFieldDefaults.colors(focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(requester).onFocusChanged { if (it.isFocused) activate() }.testTag("settings-search"),
        shape = RoundedCornerShape(28.dp), singleLine = true,
        placeholder = { Text(stringResource(R.string.settings_search)) },
        leadingIcon = { androidx.compose.animation.Crossfade(active, label = "search-back") { back ->
            if (back) IconButton(onClick = close, modifier = Modifier.testTag("settings-search-back")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back))
            } else Icon(Icons.Outlined.Search, null)
        } },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onValueChange(""); requester.requestFocus() }, modifier = Modifier.testTag("settings-search-clear")) {
                Icon(Icons.Outlined.Close, stringResource(R.string.clear_search))
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
    )
}

@Composable
internal fun ColumnScope.PreferenceSearchHint() {
    Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Icon(Icons.AutoMirrored.Outlined.ManageSearch, null, tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(92.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape).padding(14.dp))
        Text(stringResource(R.string.preferences_find), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
    }
}
