package ru.nto.guestmanagement.mobile.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds

@Composable
fun LoginScreen(
    container: AppContainer,
    sessionExpired: Boolean,
    onLoggedIn: () -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var sessionChecked by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val api = remember(container) { RequestsApi(container.httpClient) }
    // Проверяем сохранённую сессию при запуске приложения.
    LaunchedEffect(container, sessionExpired) {
        if (!sessionExpired) {
            try {
                val savedCode = container.session.current()
                if (savedCode != null) {
                    onLoggedIn()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Если хранилище недоступно, разрешаем ручной вход.
            }
        }
        sessionChecked = true
    }

    val validCode = remember(code) {
        Regex("^[A-Za-z0-9]{4}$").matches(code)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Заявки на пропуск",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = code,
            onValueChange = {
                code = it
                error = null
            },
            modifier = Modifier.testTag(TestIds.AUTH_CODE),
            label = { Text("Код сотрудника") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii
            )
        )

        if (sessionExpired) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Сессия завершена",
                modifier = Modifier.testTag(
                    TestIds.AUTH_SESSION_EXPIRED
                ),
                color = MaterialTheme.colorScheme.error
            )
        }

        if (error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error!!,
                modifier = Modifier.testTag(TestIds.AUTH_ERROR),
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                error = null

                if (!validCode || loading) return@Button

                scope.launch {
                    loading = true

                    try {
                        when (val result = api.auth(code)) {
                            is ApiResult.Success -> {
                                container.session.save(code)
                                onLoggedIn()
                            }

                            ApiResult.Unauthorized -> {
                                error = "Неверный код сотрудника"
                            }

                            ApiResult.NotFound -> {
                                error = "Сотрудник не найден"
                            }

                            is ApiResult.Failure -> {
                                error = result.message
                                    ?: "Не удалось выполнить вход"
                            }

                            ApiResult.Network -> {
                                error = "Нет связи с сервером"
                            }

                            is ApiResult.Conflict -> {
                                error = result.message
                                    ?: "Ошибка входа"
                            }

                            is ApiResult.FieldErrors -> {
                                error = "Проверьте введённые данные"
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = "Не удалось выполнить вход"
                    } finally {
                        loading = false
                    }
                }
            },
            modifier = Modifier.testTag(TestIds.AUTH_SUBMIT),
            enabled = validCode && !loading && sessionChecked
        ) {
            Text("Войти")
        }

        if (loading) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator(
                modifier = Modifier.testTag(TestIds.AUTH_LOADING)
            )
        }
    }
}
