package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.ModelEntry
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.ModelRole
import io.github.minhhoang2608.devcaption.domain.modelEntries
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

/**
 * "Model dịch" or "Model xem ảnh". Shares the view model of Cài đặt; the free lists load when this
 * screen opens.
 */
@Composable
fun ModelListRoute(vm: SettingsViewModel, kind: ModelListKind, modifier: Modifier = Modifier) {
  val state by vm.state.collectAsStateWithLifecycle()
  LaunchedEffect(vm) { vm.loadCatalog() }
  ModelListScreen(kind, state.prefs, vm.prefsActions(), modifier)
}

/** The scrolling column of a sub-screen of Cài đặt. */
@Composable
fun SettingsSubScreenColumn(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier
      .fillMaxSize()
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    content = content,
  )
}

/** The saved models numbered in try order, each with a menu, and "Thêm model". */
@Composable
fun ModelListScreen(
  kind: ModelListKind,
  prefs: PrefsState,
  actions: PrefsActions,
  modifier: Modifier = Modifier,
) {
  val models = modelEntries(prefs.models(kind))
  val screenTag =
    when (kind) {
      ModelListKind.TRANSLATE -> "screen_settings_models"
      ModelListKind.VISION -> "screen_settings_vision_models"
    }
  SettingsSubScreenColumn(modifier.testTag(screenTag)) {
    Text(
      stringResource(R.string.settings_models_order),
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 6.dp),
    )
    SettingsCard {
      models.forEachIndexed { i, model ->
        key(model.id) {
          if (i > 0) SettingsDivider(Modifier.testTag("${kind.rowTag()}_divider_$i"))
          ModelRow(
            index = i,
            model = model,
            isLast = i == models.lastIndex,
            unavailable = model.id in prefs.unavailable,
            tag = kind.rowTag(),
            onMove = { up -> actions.onMoveModel(model.id, up, kind) },
            onRemove = { actions.onRemoveModel(model.id, kind) },
          )
        }
      }
    }
    val full = kind == ModelListKind.VISION && models.size >= AppSettings.MAX_VISION_MODELS
    FilledTonalButton(
      onClick = { actions.onModelSheet(true) },
      enabled = !full,
      shape = PillShape,
      colors =
        ButtonDefaults.filledTonalButtonColors(
          containerColor = MaterialTheme.colorScheme.surface,
          contentColor = MaterialTheme.colorScheme.onSurface,
        ),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("model_add_open"),
    ) {
      Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(20.dp))
      Text(stringResource(R.string.settings_model_add), Modifier.padding(start = 8.dp))
    }
    if (full) {
      Text(
        stringResource(R.string.settings_vision_models_max),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 6.dp).testTag("model_add_limit"),
      )
    }
  }
  ModelAddSheet(kind, prefs, actions)
}

private fun ModelListKind.rowTag(): String =
  when (this) {
    ModelListKind.TRANSLATE -> "pref_model"
    ModelListKind.VISION -> "pref_vision_model"
  }

@Composable
private fun ModelRow(
  index: Int,
  model: ModelEntry,
  isLast: Boolean,
  unavailable: Boolean,
  tag: String,
  onMove: (up: Boolean) -> Unit,
  onRemove: () -> Unit,
) {
  Row(
    Modifier.fillMaxWidth().padding(start = 18.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // One TalkBack stop: number, name, role.
    Row(
      Modifier.weight(1f).semantics(mergeDescendants = true) {}.testTag("${tag}_$index"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        Modifier.clip(PillShape)
          .background(MaterialTheme.colorScheme.primaryContainer)
          .defaultMinSize(minWidth = 28.dp, minHeight = 28.dp)
          .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          "${index + 1}",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
      Column(Modifier.weight(1f)) {
        Text(model.id, style = MaterialTheme.typography.bodyLarge)
        Text(
          stringResource(
            when (model.role) {
              ModelRole.ACTIVE -> R.string.settings_model_active
              ModelRole.BACKUP -> R.string.settings_model_backup
            }
          ),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (unavailable) {
          Text(
            stringResource(R.string.pref_model_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("${tag}_unavailable_$index"),
          )
        }
      }
    }
    ModelMenu(index, model.id, isLast, tag, onMove, onRemove)
  }
}

/** The ⋮ menu. What is not possible (past an end, the only model) stays visible but disabled. */
@Composable
private fun ModelMenu(
  index: Int,
  id: String,
  isLast: Boolean,
  tag: String,
  onMove: (up: Boolean) -> Unit,
  onRemove: () -> Unit,
) {
  var open by remember { mutableStateOf(false) }

  @Composable
  fun Item(label: Int, icon: Int, enabled: Boolean, itemTag: String, onClick: () -> Unit) =
    DropdownMenuItem(
      text = { Text(stringResource(label)) },
      leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
      enabled = enabled,
      onClick = {
        open = false
        onClick()
      },
      modifier = Modifier.testTag(itemTag),
    )

  Box {
    IconButton(
      onClick = { open = true },
      modifier = Modifier.size(48.dp).testTag("${tag}_menu_$index"),
    ) {
      Icon(
        painterResource(R.drawable.ic_more_vert),
        stringResource(R.string.settings_model_menu, id),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    DropdownMenu(
      expanded = open,
      onDismissRequest = { open = false },
      shape = MaterialTheme.shapes.small,
      // The menu is a popup window: the resource-id export of the shell does not reach it.
      modifier = Modifier.semantics { testTagsAsResourceId = true },
    ) {
      Item(R.string.pref_move_up, R.drawable.ic_arrow_up, index > 0, "${tag}_up_$index") {
        onMove(true)
      }
      Item(R.string.pref_move_down, R.drawable.ic_arrow_down, !isLast, "${tag}_down_$index") {
        onMove(false)
      }
      Item(
        R.string.pref_model_remove,
        R.drawable.ic_delete,
        index > 0 || !isLast,
        "${tag}_remove_$index",
        onRemove,
      )
    }
  }
}
