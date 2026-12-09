package ru.nto.guestmanagement.mobile.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestDetails
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.data.formatDateTime
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate
import ru.nto.guestmanagement.mobile.ui.refresh.ResumeEffect
import ru.nto.guestmanagement.mobile.ui.common.StatusLabel

@Composable
fun RequestDetailsScreen(
    container: AppContainer,
    requestId: Long,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    var details by remember { mutableStateOf<RequestDetails?>(null) }
    var loading by remember { mutableStateOf(false) }
    var canceling by remember { mutableStateOf(false) }
    var showCancelDialog by rememberSaveable { mutableStateOf(false) }

    var error by remember { mutableStateOf<String?>(null) }
    var offline by remember { mutableStateOf(false) }
    var cancelError by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val api = remember { RequestsApi(container.httpClient) }
    val refreshGate = remember { RefreshGate() }

    fun loadDetails() {
        refreshGate.launch(scope) {
            loading = true
            error = null
            offline = false

            try {
                val code = container.session.current()

                if (code == null) {
                    onSessionExpired()
                    return@launch
                }

                when (val result = api.get(code, requestId)) {
                    is ApiResult.Success -> {
                        details = result.value
                    }

                    ApiResult.Unauthorized -> {
                        container.session.clear()
                        onSessionExpired()
                    }

                    ApiResult.NotFound -> {
                        if (details == null) {
                            error = "Заявка не найдена"
                        } else {
                            offline = true
                        }
                    }

                    is ApiResult.Conflict -> {
                        if (details == null) {
                            error = result.message ?: "Не удалось загрузить заявку"
                        } else {
                            offline = true
                        }
                    }

                    is ApiResult.FieldErrors -> {
                        if (details == null) {
                            error = "Не удалось загрузить заявку"
                        } else {
                            offline = true
                        }
                    }

                    is ApiResult.Failure -> {
                        if (details == null) {
                            error = result.message ?: "Не удалось загрузить заявку"
                        } else {
                            offline = true
                        }
                    }
                    ApiResult.Network -> {
                        if (details == null) {
                            error = "Нет подключения к серверу. Проверьте интернет и повторите попытку."
                        } else {
                            offline = true
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (details == null) {
                    error = "Не удалось связаться с сервером"
                } else {
                    offline = true
                }
            } finally {
                loading = false
            }
        }
    }

    fun cancelRequest() {
        if (canceling) return

        scope.launch {
            canceling = true
            cancelError = null

            try {
                val code = container.session.current()

                if (code == null) {
                    onSessionExpired()
                    return@launch
                }

                when (val result = api.cancel(code, requestId)) {
                    is ApiResult.Success -> {
                        details = result.value
                        showCancelDialog = false
                        cancelError = null
                    }

                    ApiResult.Unauthorized -> {
                        container.session.clear()
                        onSessionExpired()
                    }

                    ApiResult.NotFound -> {
                        showCancelDialog = false
                        cancelError = "Заявка не найдена"
                    }

                    is ApiResult.Conflict -> {
                        showCancelDialog = false
                        cancelError = "Заявка уже рассмотрена"
                        loadDetails()
                    }

                    is ApiResult.FieldErrors -> {
                        showCancelDialog = false
                        cancelError = "Не удалось отменить заявку"
                    }

                    is ApiResult.Failure -> {
                        showCancelDialog = false
                        cancelError = result.message ?: "Не удалось отменить заявку"
                    }

                    ApiResult.Network -> {
                        showCancelDialog = false
                        cancelError = "Нет подключения к серверу. Попробуйте ещё раз."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showCancelDialog = false
                cancelError = "Не удалось связаться с сервером"
            } finally {
                canceling = false
            }
        }
    }

    ResumeEffect {
        loadDetails()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.testTag(TestIds.DETAILS_BACK)
                ) {
                    Text("Назад")
                }

                Text(
                    text = "Детали заявки",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { loadDetails() },
                    enabled = !loading,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(TestIds.DETAILS_REFRESH)
                ) {
                    Text("Обновить")
                }
            }

            if (loading && details == null) {
                CircularProgressIndicator()
            }

            if (offline) {
                Text(
                    text = "Нет подключения к серверу",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(TestIds.DETAILS_OFFLINE)
                )
            }

            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(TestIds.DETAILS_ERROR)
                )

                Button(
                    onClick = { loadDetails() },
                    enabled = !loading,
                    modifier = Modifier.testTag(TestIds.DETAILS_RETRY)
                ) {
                    Text("Повторить")
                }
            }

            details?.let { request ->
                DetailField(
                    title = "Номер заявки",
                    value = request.id.toString(),
                    tag = TestIds.DETAILS_ID
                )

                DetailField(
                    title = "ФИО",
                    value = request.fullName,
                    tag = TestIds.DETAILS_NAME
                )

                DetailField(
                    title = "Телефон",
                    value = request.phone,
                    tag = TestIds.DETAILS_PHONE
                )

                request.organization
                    ?.takeIf { it.isNotBlank() }
                    ?.let { organization ->
                        DetailField(
                            title = "Организация",
                            value = organization,
                            tag = TestIds.DETAILS_ORGANIZATION
                        )
                    }

                DetailField(
                    title = "Цель посещения",
                    value = request.purpose,
                    tag = TestIds.DETAILS_PURPOSE
                )

                DetailField(
                    title = "Начало посещения",
                    value = formatDateTime(request.validFrom),
                    tag = TestIds.DETAILS_VALID_FROM
                )

                DetailField(
                    title = "Окончание посещения",
                    value = formatDateTime(request.validTo),
                    tag = TestIds.DETAILS_VALID_TO
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Статус",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    StatusLabel(
                        status = request.status,
                        tag = TestIds.DETAILS_STATUS
                    )
                }

                DetailField(
                    title = "Создана",
                    value = formatDateTime(request.createdAt),
                    tag = TestIds.DETAILS_CREATED_AT
                )

                DetailField(
                    title = "Последнее обновление",
                    value = formatDateTime(request.updatedAt),
                    tag = TestIds.DETAILS_UPDATED_AT
                )

                if (request.status == RequestStatus.REJECTED) {
                    DetailField(
                        title = "Комментарий охраны",
                        value = request.comment?.takeIf { it.isNotBlank() } ?: "Нет комментария",
                        tag = TestIds.DETAILS_COMMENT
                    )
                }

                if (canceling) {
                    CircularProgressIndicator()
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (cancelError != null) {
            Text(
                text = cancelError.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestIds.DETAILS_CANCEL_ERROR)
            )
        }

        if (details?.status == RequestStatus.PENDING) {
            Button(
                onClick = {
                    cancelError = null
                    showCancelDialog = true
                },
                enabled = !canceling,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestIds.DETAILS_CANCEL)
            ) {
                Text("Отменить заявку")
            }
        }
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!canceling) showCancelDialog = false
            },
            title = {
                Text("Отменить заявку?")
            },
            text = {
                Text("Вы действительно хотите отменить эту заявку?")
            },
            confirmButton = {
                TextButton(
                    onClick = { cancelRequest() },
                    enabled = !canceling,
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL_CONFIRM)
                ) {
                    Text("Отменить заявку")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCancelDialog = false },
                    enabled = !canceling,
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL_DISMISS)
                ) {
                    Text("Назад")
                }
            }
        )
    }
}

@Composable
private fun DetailField(
    title: String,
    value: String,
    tag: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.testTag(tag)
        )
    }
}
