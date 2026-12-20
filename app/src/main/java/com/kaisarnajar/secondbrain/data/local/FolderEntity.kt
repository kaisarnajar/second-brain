package com.kaisarnajar.secondbrain.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A folder notes can be put in. A note is in one folder or none. */
@Entity(tableName = "folders", indices = [Index(value = ["name"], unique = true)])
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

/** A folder with how many notes are in it. */
data class FolderWithCount(
    val id: Long,
    val name: String,
    val count: Int
)
