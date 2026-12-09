package ru.nto.guestmanagement.mobile.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestSummary
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate
import ru.nto.guestmanagement.mobile.ui.refresh.ResumeEffect
import ru.nto.guestmanagement.mobile.ui.statusColor

@Composable
fun RequestListScreen(
    container: AppContainer,
    onOpenDetails: (Long) -> Unit,
    onAddRequest: () -> Unit,
    onLogout: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val api = remember(container) { RequestsApi(container.httpClient) }
    val scope = rememberCoroutineScope()
    val gate = remember { RefreshGate() }

    var selectedStatus by remember {
        mutableStateOf<RequestStatus?>(null)
    }
    var requests by remember {
        mutableStateOf<List<RequestSummary>>(emptyList())
    }
    var loading by remember { mutableStateOf(false) }
    var hasLoaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var offline by remember { mutableStateOf(false) }
    var sessionExpiredHandled by remember { mutableStateOf(false) }

    // Версия последнего актуального обновления.
    var refreshVersion by remember { mutableIntStateOf(0) }

    fun refresh(status: RequestStatus? = selectedStatus) {
        val version = ++refreshVersion

        val job = gate.launch(scope) {
            loading = true
            error = null
            offline = false

            try {
                val code = container.session.current()

                if (code == null) {
                    if (!sessionExpiredHandled) {
                        sessionExpiredHandled = true
                        onSessionExpired()
                    }
                    return@launch
                }

                when (val result = api.list(code, status)) {
                    is ApiResult.Success -> {
                        requests = result.value
                        hasLoaded = true
                    }

                    ApiResult.Unauthorized -> {
                        container.session.clear()
                        if (!sessionExpiredHandled) {
                            sessionExpiredHandled = true
                            onSessionExpired()
                        }
                    }

                    ApiResult.Network -> {
                        if (hasLoaded) {
                            offline = true
                        } else {
                            error = "Не удалось загрузить заявки. Проверьте подключение к интернету."
                        }
                    }
                    is ApiResult.Failure -> {
                        if (hasLoaded) {
                            offline = true
                        } else {
                            error = result.message
                                ?: "Не удалось загрузить заявки"
                        }
                    }

                    ApiResult.NotFound -> {
                        if (hasLoaded) {
                            offline = true
                        } else {
                            error = "Список заявок не найден"
                        }
                    }

                    is ApiResult.Conflict -> {
                        if (hasLoaded) {
                            offline = true
                        } else {
                            error = result.message ?: "Не удалось загрузить заявки"
                        }
                    }

                    is ApiResult.FieldErrors -> {
                        if (hasLoaded) {
                            offline = true
                        } else {
                            error = "Ошибка загрузки заявок"
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (hasLoaded) {
                    offline = true
                } else {
                    error = "Не удалось загрузить заявки. Проверьте подключение к интернету."
                }
            } finally {
                if (version == refreshVersion) {
                    loading = false
                }
            }
        }

        if (job == null) {
            refreshVersion--
        }
    }

    ResumeEffect {
        if (!sessionExpiredHandled) {
            refresh(selectedStatus)
        }
    }

    val filters = listOf(
        null to "Все",
        RequestStatus.PENDING to "На рассмотрении",
        RequestStatus.APPROVED to "Одобрены",
        RequestStatus.REJECTED to "Отклонены",
        RequestStatus.CANCELLED to "Отменены",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Заявки на пропуск",
                style = MaterialTheme.typography.titleLarge
            )

            TextButton(
                onClick = {
                    gate.cancel()
                    scope.launch {
                        container.session.clear()
                        onLogout()
                    }
                },
                modifier = Modifier.testTag(TestIds.REQUESTS_LOGOUT)
            ) {
                Text("Выйти")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            filters.forEach { (status, label) ->
                val tag = when (status) {
                    null -> TestIds.REQUESTS_FILTER_ALL
                    RequestStatus.PENDING -> TestIds.REQUESTS_FILTER_PENDING
                    RequestStatus.APPROVED -> TestIds.REQUESTS_FILTER_APPROVED
                    RequestStatus.REJECTED -> TestIds.REQUESTS_FILTER_REJECTED
                    RequestStatus.CANCELLED -> TestIds.REQUESTS_FILTER_CANCELLED
                }

                FilterChip(
                    modifier = Modifier
                        .weight(1f)
                        .testTag(tag),
                    selected = selectedStatus == status,
                    onClick = {
                        if (selectedStatus != status) {
                            selectedStatus = status
                            gate.cancel()
                            refresh(status)
                        }
                    },
                    label = {
                        Text(
                            text = when (status) {
                                null -> "Все"
                                RequestStatus.PENDING -> "Ждут"
                                RequestStatus.APPROVED -> "Одобр."
                                RequestStatus.REJECTED -> "Откл."
                                RequestStatus.CANCELLED -> "Отмен."
                            },
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    },
                    shape = RoundedCornerShape(10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    refresh(selectedStatus)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag(TestIds.REQUESTS_REFRESH),
                enabled = !loading
            ) {
                Text("Обновить")
            }

            Button(
                onClick = onAddRequest,
                modifier = Modifier
                    .weight(1f)
                    .testTag(TestIds.REQUESTS_ADD)
            ) {
                Text("Добавить заявку")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (loading && !hasLoaded) {
            CircularProgressIndicator(
                modifier = Modifier.padding(16.dp)
            )
        }

        if (offline) {
            Text(
                text = "Нет связи. Проверьте подключение к интернету.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .testTag(TestIds.REQUESTS_OFFLINE)
            )
        }

        if (error != null) {
            Text(
                text = error ?: "",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .testTag(TestIds.REQUESTS_ERROR)
            )
        }

        if (hasLoaded && requests.isEmpty() && error == null && !offline) {
            Text(
                text = "Заявок нет",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag(TestIds.REQUESTS_EMPTY)
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(
                items = requests,
                key = { _, request -> request.id }
            ) { index, request ->
                RequestCard(
                    request = request,
                    index = index,
                    onClick = {
                        onOpenDetails(request.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun RequestCard(
    request: RequestSummary,
    index: Int,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestIds.requestsPos(index))
            .pointerInput(request.id) {
                detectTapGestures(
                    onTap = { onClick() }
                )
            }
            .semantics(mergeDescendants = false) {
                onClick(label = "Открыть заявку") {
                    onClick()
                    true
                }
            }
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 12.dp,
                vertical = 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = request.fullName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(TestIds.REQUEST_NAME)
            )

            Text(
                text = formatDate(request.validFrom),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag(TestIds.REQUEST_DATE)
            )

            Text(
                text = "${formatTime(request.validFrom)}–${formatTime(request.validTo)}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag(TestIds.REQUEST_TIME)
            )

            Text(
                text = stringResource(request.status.label),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .statusColor(colorResource(request.status.color))
                    .testTag(TestIds.REQUEST_STATUS)
            )
        }
    }
}

private fun formatDate(value: String): String {
    return try {
        val date = java.time.LocalDate.parse(value.take(10))
        date.format(
            java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
        )
    } catch (e: Exception) {
        value.take(10)
    }
}

private fun formatTime(value: String): String {
    return try {
        value.substringAfter("T").take(5)
    } catch (e: Exception) {
        value
    }
}
