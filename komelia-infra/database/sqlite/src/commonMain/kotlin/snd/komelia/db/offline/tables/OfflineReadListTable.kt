package snd.komelia.db.offline.tables

import org.jetbrains.exposed.v1.core.Table

object OfflineReadListTable : Table("READLIST") {
    val id = text("id")
    val mediaServerId = text("server_id")
    val name = text("name")
    val summary = text("summary")
    val ordered = bool("ordered")
    val createdDate = long("created_date")
    val lastModifiedDate = long("last_modified_date")

    override val primaryKey = PrimaryKey(id)

    init {
        foreignKey(mediaServerId, target = OfflineMediaServerTable.primaryKey)
    }
}

object OfflineReadListBookTable : Table("READLIST_BOOK") {
    val readListId = text("readlist_id")
    val bookId = text("book_id")
    val number = integer("number")

    override val primaryKey = PrimaryKey(readListId, bookId)

    init {
        foreignKey(readListId, target = OfflineReadListTable.primaryKey)
    }
}
