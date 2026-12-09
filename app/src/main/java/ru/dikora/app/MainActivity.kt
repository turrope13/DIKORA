package ru.dikora.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dikora.app.data.backup.RestoreOperationJournal
import ru.dikora.app.data.backup.RestoreStartupDecision
import ru.dikora.app.data.backup.RestoreStartupPolicy
import ru.dikora.app.ui.theme.DikoraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var decision by remember { mutableStateOf<RestoreStartupDecision?>(null) }
            var attempt by remember { mutableIntStateOf(0) }
            LaunchedEffect(attempt) {
                decision = null
                decision = withContext(Dispatchers.IO) {
                    RestoreStartupPolicy.assess(RestoreOperationJournal(applicationContext.filesDir))
                }
            }
            if (decision == RestoreStartupDecision.NO_PENDING_OPERATION) {
                DikoraApp()
            } else {
                DikoraTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (decision == null) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(16.dp))
                                Text("Проверка состояния данных…")
                            } else {
                                Text("Защита данных", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(12.dp))
                                Text(when (decision) {
                                    RestoreStartupDecision.PREPARATION_INTERRUPTED -> "Обнаружена незавершённая подготовка восстановления."
                                    RestoreStartupDecision.RECOVERY_REQUIRED -> "Обнаружена незавершённая операция восстановления."
                                    else -> "Не удалось прочитать журнал восстановления."
                                })
                                Spacer(Modifier.height(12.dp))
                                Text("Обычный запуск приостановлен. Данные не удалены этим экраном. Автоматический откат пока недоступен.")
                                Spacer(Modifier.height(20.dp))
                                Button(onClick = { attempt++ }) { Text("Повторить проверку") }
                            }
                        }
                    }
                }
            }
        }
    }
}
