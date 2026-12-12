package com.example.caso_semestral.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

val ColorCampoCorrecto = Color(0xFF2E7D32)

// Campo de formulario con ícono, estado visual (error / correcto) y mensaje animado.
// NO decide si el valor es válido: recibe `error` ya calculado por la lógica (Validaciones.kt, QuizForm.kt).
//
// El error se muestra cuando el usuario ya escribió algo, salió del campo,
// o intentó enviar el formulario (mostrarErrorYa).
@Composable
fun CampoFormulario(
    valor: String,
    onCambio: (String) -> Unit,
    etiqueta: String,
    icono: ImageVector,
    error: String?,                         // null = el valor es válido
    modifier: Modifier = Modifier,
    ayuda: String? = null,                  // texto neutro bajo el campo cuando no hay error
    esContrasena: Boolean = false,
    mostrarErrorYa: Boolean = false,        // el usuario pulsó el botón con datos inválidos
    errorExterno: String? = null,           // error que viene de otro lado (ej. el servidor)
    marcarError: Boolean = false,           // pinta el campo de error sin mensaje propio
    multilinea: Boolean = false,            // enunciados y descripciones largas
    minLineas: Int = 2,
    mostrarCorrecto: Boolean = true,        // false en campos opcionales: no marcan "correcto"
    teclado: KeyboardType = KeyboardType.Text,
    accion: ImeAction = ImeAction.Next,
    alAceptar: () -> Unit = {},
    colores: TextFieldColors? = null,       // para fondos oscuros (ej. la tarjeta verde del Inicio)
    colorNeutro: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    colorError: Color = MaterialTheme.colorScheme.error,
    colorCorrecto: Color = ColorCampoCorrecto
) {
    var tuvoFoco by remember { mutableStateOf(false) }
    var perdioFoco by remember { mutableStateOf(false) }
    var verClave by remember { mutableStateOf(false) }

    val visible = mostrarErrorYa || perdioFoco || valor.isNotEmpty()
    val mensaje = errorExterno ?: if (visible) error else null
    val hayError = mensaje != null || marcarError
    val correcto = mostrarCorrecto && !hayError && visible && error == null && valor.isNotBlank()

    val colorIcono = when {
        hayError -> colorError
        correcto -> colorCorrecto
        else -> colorNeutro
    }

    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        leadingIcon = { Icon(icono, contentDescription = null, tint = colorIcono) },
        trailingIcon = {
            if (esContrasena) {
                IconButton(onClick = { verClave = !verClave }) {
                    Icon(
                        if (verClave) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (verClave) "Ocultar contraseña" else "Mostrar contraseña"
                    )
                }
            } else {
                Crossfade(
                    targetState = when {
                        hayError -> 1
                        correcto -> 2
                        else -> 0
                    },
                    label = "estadoCampo"
                ) { estado ->
                    when (estado) {
                        1 -> Icon(Icons.Default.Error, contentDescription = "Campo con error", tint = colorError)
                        2 -> Icon(Icons.Default.CheckCircle, contentDescription = "Campo correcto", tint = colorCorrecto)
                        else -> Spacer(Modifier.size(24.dp))
                    }
                }
            }
        },
        isError = hayError,
        supportingText = { MensajeAnimado(mensaje ?: ayuda) },
        singleLine = !multilinea,
        minLines = if (multilinea) minLineas else 1,
        visualTransformation = if (esContrasena && !verClave) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (esContrasena) KeyboardType.Password else teclado,
            imeAction = if (multilinea) ImeAction.Default else accion
        ),
        keyboardActions = KeyboardActions(
            onDone = { alAceptar() },
            onSearch = { alAceptar() },
            onGo = { alAceptar() }
        ),
        colors = colores ?: OutlinedTextFieldDefaults.colors(),
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { foco ->
                if (foco.isFocused) tuvoFoco = true else if (tuvoFoco) perdioFoco = true
            }
    )
}

// Mensaje de error con ícono que aparece y desaparece con animación
// (para errores que no pertenecen a un campo de texto: elegir una asignatura, el resumen del formulario...)
@Composable
fun AvisoError(mensaje: String?, modifier: Modifier = Modifier) {
    var ultimo by remember { mutableStateOf("") }
    LaunchedEffect(mensaje) { if (mensaje != null) ultimo = mensaje }

    AnimatedVisibility(visible = mensaje != null, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Error,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                mensaje ?: ultimo,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}