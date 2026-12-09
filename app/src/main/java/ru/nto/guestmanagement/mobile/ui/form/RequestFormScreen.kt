package ru.nto.guestmanagement.mobile.ui.form

import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.CreateRequestBody
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.data.toApi
import ru.nto.guestmanagement.mobile.ui.TestIds
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

@Composable
fun RequestFormScreen(
    container: ru.nto.guestmanagement.mobile.di.AppContainer,
    onBack: () -> Unit,
    onCreated: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var organization by rememberSaveable { mutableStateOf("") }
    var purpose by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    var timeFrom by rememberSaveable { mutableStateOf("") }
    var timeTo by rememberSaveable { mutableStateOf("") }

    var loading by remember { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var commonError by remember { mutableStateOf<String?>(null) }

    val serverErrors = remember { mutableStateMapOf<String, String>() }
    val scope = rememberCoroutineScope()
    val api = remember { RequestsApi(container.httpClient) }

    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)
    }
    val timeFormatter = remember {
        DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)
    }

    fun parsedDate(): LocalDate? =
        try {
            LocalDate.parse(date, dateFormatter)
        } catch (_: Exception) {
            null
        }

    fun parsedTime(value: String): LocalTime? =
        try {
            LocalTime.parse(value, timeFormatter)
        } catch (_: Exception) {
            null
        }

    val normalizedName = fullName.trim()
    val normalizedPhone = phone.trim()
    val normalizedOrganization = organization.trim()
    val normalizedPurpose = purpose.trim()

    val validDate = parsedDate()
    val startTime = parsedTime(timeFrom)
    val endTime = parsedTime(timeTo)

    val validFrom = if (validDate != null && startTime != null) {
        LocalDateTime.of(validDate, startTime)
    } else null

    val validTo = if (validDate != null && endTime != null) {
        LocalDateTime.of(validDate, endTime)
    } else null

    val now = container.timeProvider.now()

    val clientErrors = remember(
        submitted,
        fullName,
        phone,
        organization,
        purpose,
        date,
        timeFrom,
        timeTo,
        now
    ) {
        buildMap {
            if (submitted) {
                if (normalizedName.length !in 5..150) {
                    put("fullName", "Введите ФИО от 5 до 150 символов")
                }

                if (!Regex("""\+7[0-9]{10}""").matches(normalizedPhone)) {
                    put("phone", "Введите номер в формате +79991234567")
                }

                if (normalizedOrganization.length > 150) {
                    put("organization", "Не более 150 символов")
                }

                if (normalizedPurpose.length !in 5..200) {
                    put("purpose", "Введите цель от 5 до 200 символов")
                }

                if (validDate == null) {
                    put("date", "Введите существующую дату в формате ДД.ММ.ГГГГ")
                }

                if (validDate != null) {
                    if (startTime == null) {
                        put("validFrom", "Введите время в формате ЧЧ:ММ")
                    } else if (validFrom != null && validFrom.isBefore(now)) {
                        put("validFrom", "Начало не может быть раньше текущего времени")
                    }

                    if (endTime == null) {
                        put("validTo", "Введите время в формате ЧЧ:ММ")
                    } else if (
                        validFrom != null &&
                        validTo != null &&
                        (validTo <= validFrom || validTo.toLocalDate() != validFrom.toLocalDate())
                    ) {
                        put("validTo", "Окончание должно быть позже начала в тот же день")
                    }
                }
            }
        }
    }

    fun errorFor(field: String): String? =
        clientErrors[field] ?: serverErrors[field]

    fun editField(field: String, update: () -> Unit) {
        update()
        serverErrors.remove(field)
        commonError = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag(TestIds.FORM_BACK)
            ) {
                Text("Назад")
            }

            Text(
                text = "Новая заявка",
                style = MaterialTheme.typography.titleLarge
            )
        }

        OutlinedTextField(
            value = fullName,
            onValueChange = {
                editField("fullName") { fullName = it }
            },
            modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_FULL_NAME),
            label = { Text("ФИО гостя") },
            singleLine = true,
            isError = errorFor("fullName") != null
        )
        errorFor("fullName")?.let { FieldError(it, TestIds.FORM_ERROR_FULL_NAME) }

        OutlinedTextField(
            value = phone,
            onValueChange = {
                editField("phone") { phone = it }
            },
            modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_PHONE),
            label = { Text("Телефон") },
            placeholder = { Text("+79991234567") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            isError = errorFor("phone") != null
        )
        errorFor("phone")?.let { FieldError(it, TestIds.FORM_ERROR_PHONE) }

        OutlinedTextField(
            value = organization,
            onValueChange = {
                editField("organization") { organization = it }
            },
            modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_ORGANIZATION),
            label = { Text("Организация (необязательно)") },
            singleLine = true,
            isError = errorFor("organization") != null
        )
        errorFor("organization")?.let {
            FieldError(it, TestIds.FORM_ERROR_ORGANIZATION)
        }

        OutlinedTextField(
            value = purpose,
            onValueChange = {
                editField("purpose") { purpose = it }
            },
            modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_PURPOSE),
            label = { Text("Цель визита") },
            isError = errorFor("purpose") != null,
            minLines = 2
        )
        errorFor("purpose")?.let { FieldError(it, TestIds.FORM_ERROR_PURPOSE) }

        Text(
            text = "Дата посещения",
            style = MaterialTheme.typography.labelLarge
        )
        OutlinedTextField(
            value = date,
            onValueChange = {
                editField("date") {
                    date = it
                }
            },
            modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_DATE),
            label = { Text("ДД.ММ.ГГГГ") },
            placeholder = { Text("14.10.2026") },
            singleLine = true,
            isError = errorFor("date") != null
        )
        errorFor("date")?.let { FieldError(it, TestIds.FORM_ERROR_DATE) }

        OutlinedTextField(
            value = timeFrom,
            onValueChange = {
                editField("validFrom") { timeFrom = it }
            },
            modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_TIME_FROM),
            label = { Text("Время начала (ЧЧ:ММ)") },
            placeholder = { Text("10:00") },
            singleLine = true,
            isError = errorFor("validFrom") != null
        )
        errorFor("validFrom")?.let {
            FieldError(it, TestIds.FORM_ERROR_VALID_FROM)
        }

        OutlinedTextField(
            value = timeTo,
            onValueChange = {
                editField("validTo") { timeTo = it }
            },
            modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_TIME_TO),
            label = { Text("Время окончания (ЧЧ:ММ)") },
            placeholder = { Text("16:00") },
            singleLine = true,
            isError = errorFor("validTo") != null
        )
        errorFor("validTo")?.let {
            FieldError(it, TestIds.FORM_ERROR_VALID_TO)
        }

        commonError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(TestIds.FORM_ERROR_COMMON)
            )
        }

        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.testTag(TestIds.FORM_LOADING)
            )
        }

        Button(
            onClick = {
                if (loading) return@Button

                submitted = true

                if (clientErrors.isNotEmpty()) return@Button

                val from = validFrom ?: return@Button
                val to = validTo ?: return@Button

                scope.launch {
                    loading = true
                    commonError = null

                    try {
                        val code = container.session.current()

                        if (code == null) {
                            onSessionExpired()
                            return@launch
                        }

                        val result = api.create(
                            code,
                            CreateRequestBody(
                                fullName = normalizedName,
                                phone = normalizedPhone,
                                organization = normalizedOrganization.ifEmpty { null },
                                purpose = normalizedPurpose,
                                validFrom = from.toApi(),
                                validTo = to.toApi()
                            )
                        )

                        when (result) {
                            is ApiResult.Success -> onCreated()

                            ApiResult.Unauthorized -> {
                                container.session.clear()
                                onSessionExpired()
                            }

                            is ApiResult.FieldErrors -> {
                                serverErrors.clear()
                                serverErrors.putAll(result.errors)
                            }

                            is ApiResult.Conflict -> {
                                commonError =
                                    "На это время уже есть заявка для указанного телефона"
                            }

                            ApiResult.Network -> {
                                commonError = "Нет связи с сервером. Проверьте подключение и повторите попытку."
                            }

                            ApiResult.NotFound -> {
                                commonError = "Заявка не найдена"
                            }

                            is ApiResult.Failure -> {
                                commonError = result.message ?: "Не удалось создать заявку"
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        commonError = "Не удалось выполнить запрос. Попробуйте ещё раз."
                    } finally {
                        loading = false
                    }
                }
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_SUBMIT)
        ) {
            Text("Отправить заявку")
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun FieldError(
    message: String,
    tag: String
) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.testTag(tag)
    )
}
