package com.focusgate.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A resolved, user-visible blocking rule.
 *
 * The rule table is the canonical, exportable representation of "what does FocusGate
 * block and where". It is kept in sync with the per-application configuration so that
 * configuration export/import produces a human readable rule list.
 */
@Entity(
    tableName = "blocking_rule",
    indices = [Index(value = ["packageName"]), Index(value = ["section"])],
)
data class BlockingRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    /** Name of the [com.focusgate.core.model.ContentSection] this rule applies to. */
    val section: String,
    /** True when the rule blocks the section, false when it explicitly protects it. */
    val blocked: Boolean = true,
    /** True when the user (or a default) enabled this rule. */
    val enabled: Boolean = true,
    /** Free-form explanation shown in the UI. */
    val description: String = "",
    val updatedAt: Long = 0L,
)
