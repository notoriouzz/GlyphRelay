package com.tartaruzz.glyphrelay.fixture

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/** Fields as Compose apps build them. Start it with `adb shell am start -n <package>/.ComposeFixtureActivity`. */
class ComposeFixtureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Column(Modifier.padding(top = 48.dp, start = 16.dp)) {
                Field("Plain")
                OutlinedTextField(rememberTextFieldState(), label = { Text("State") })
                Field("Email", KeyboardType.Email)
                Field("Hidden", KeyboardType.Password, PasswordVisualTransformation())
                // Shown as plain text. Only the label can still reveal what it is.
                Field("Password", KeyboardType.Password)
                Field("Unlabeled secret", KeyboardType.Password)
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    type: KeyboardType = KeyboardType.Text,
    transformation: VisualTransformation = VisualTransformation.None,
) {
    var text by remember { mutableStateOf("") }
    OutlinedTextField(
        text, { text = it }, label = { Text(label) }, singleLine = true,
        visualTransformation = transformation, keyboardOptions = KeyboardOptions(keyboardType = type),
    )
}
