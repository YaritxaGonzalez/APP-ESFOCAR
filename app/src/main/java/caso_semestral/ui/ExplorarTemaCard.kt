package com.example.caso_semestral.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.caso_semestral.VerdeInstitucional
import com.example.caso_semestral.data.ResultadoTema
import com.example.caso_semestral.validarTema
import com.example.caso_semestral.viewmodel.ExplorarViewModel

private val VerdeClaro = Color(0xFF8FD3A4)
private val TextoClaro = Color(0xFFF1F1F1)

// Tarjeta del Inicio: busca un tema en Wikipedia (API externa) y muestra su resumen
@Composable
fun ExplorarTemaCard(vm: ExplorarViewModel = viewModel()) {
    val estado by vm.estado.collectAsState()
    var tema by remember { mutableStateOf("") }
    val temaMalo = tema.isNotEmpty() && !validarTema(tema)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = VerdeInstitucional)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("AMPLÍA UN TEMA", color = VerdeClaro, fontSize = 11.sp)
            Text("Buscar en Wikipedia", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Escribe un concepto y mira su resumen.", color = TextoClaro, fontSize = 14.sp)

            OutlinedTextField(
                value = tema,
                onValueChange = { tema = it },
                label = { Text("Tema (ej. Algoritmo)") },
                singleLine = true,
                isError = temaMalo,
                supportingText = { if (temaMalo) Text("Escribe al menos 3 caracteres") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = VerdeClaro,
                    unfocusedBorderColor = TextoClaro,
                    focusedLabelColor = VerdeClaro,
                    unfocusedLabelColor = TextoClaro,
                    cursorColor = VerdeClaro,
                    errorTextColor = Color.White,
                    errorSupportingTextColor = Color(0xFFFFB4AB)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { vm.buscar(tema) },
                enabled = validarTema(tema) && !estado.cargando,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = VerdeInstitucional
                )
            ) {
                if (estado.cargando) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = VerdeInstitucional)
                } else {
                    Text("Buscar", fontWeight = FontWeight.Bold)
                }
            }

            when (val resultado = estado.resultado) {
                is ResultadoTema.Exito -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(resultado.titulo, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (!resultado.descripcion.isNullOrBlank()) {
                        Text(resultado.descripcion, color = VerdeClaro, fontSize = 13.sp)
                    }
                    Text(resultado.resumen, color = TextoClaro, fontSize = 14.sp)
                    Text("Fuente: Wikipedia (es.wikipedia.org)", color = VerdeClaro, fontSize = 11.sp)
                }
                ResultadoTema.NoEncontrado ->
                    Text("No se encontró ese tema. Prueba con otro término.", color = TextoClaro, fontSize = 14.sp)
                ResultadoTema.SinConexion ->
                    Text("Sin conexión. Esta función necesita internet.", color = Color(0xFFFFB74D), fontSize = 14.sp)
                ResultadoTema.ErrorServidor ->
                    Text("No se pudo obtener el resumen. Inténtalo más tarde.", color = Color(0xFFFFB4AB), fontSize = 14.sp)
                null -> Unit
            }
        }
    }
}