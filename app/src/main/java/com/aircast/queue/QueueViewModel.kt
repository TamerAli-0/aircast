package com.aircast.queue

import androidx.lifecycle.ViewModel
import com.aircast.domain.model.QueueItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class QueueViewModel @Inject constructor(
    private val queueRepository: QueueRepository
) : ViewModel() {

    val queue: StateFlow<List<QueueItem>> = queueRepository.queue

    fun remove(id: String) = queueRepository.remove(id)

    fun move(fromIndex: Int, toIndex: Int) = queueRepository.move(fromIndex, toIndex)

    fun clear() = queueRepository.clear()
}
