package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow

sealed interface PackState {
  data object NotDownloaded : PackState

  data class Downloading(val percent: Int) : PackState

  data object Downloaded : PackState

  data object WifiRequired : PackState

  data object Failed : PackState
}

/** Download and removal of the offline translation pack. */
interface OfflinePackManager {
  val state: Flow<PackState>

  suspend fun download()

  suspend fun delete()
}
