package com.example.diarytripeljump.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Многострочный ввод с отдельным просторным редактором для длинного текста. */
@Composable
fun ExpandableTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = 4,
    textStyle: TextStyle = LocalTextStyle.current,
    shape: Shape = OutlinedTextFieldDefaults.shape,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        supportingText = {
            Column {
                supportingText?.invoke()
                if (value.isNotEmpty()) {
                    TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(0.dp)) {
                        Text("Развернуть текст")
                    }
                }
            }
        },
        isError = isError,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        textStyle = textStyle,
        shape = shape,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions
    )
    if (expanded) {
        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f).imePadding().padding(12.dp),
                shape = MaterialTheme.shapes.large
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Полный текст", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = value,
                        onValueChange = onValueChange,
                        label = label,
                        placeholder = placeholder,
                        prefix = prefix,
                        isError = isError,
                        supportingText = supportingText,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        keyboardOptions = keyboardOptions.copy(imeAction = androidx.compose.ui.text.input.ImeAction.Default),
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                    TextButton(onClick = { expanded = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("Готово")
                    }
                }
            }
        }
    }
}
