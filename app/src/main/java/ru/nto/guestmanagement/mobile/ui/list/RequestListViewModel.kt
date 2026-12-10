package ru.nto.guestmanagement.mobile.ui.list

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestSummary

class RequestListViewModel : ViewModel() {
    val selectedStatus = mutableStateOf<RequestStatus?>(null)
    val requests = mutableStateOf<List<RequestSummary>>(emptyList())
    val loading = mutableStateOf(false)
    val hasLoaded = mutableStateOf(false)
    val error = mutableStateOf<String?>(null)
    val offline = mutableStateOf(false)
    val sessionExpiredHandled = mutableStateOf(false)
    val refreshVersion = mutableIntStateOf(0)
}
