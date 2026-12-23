package org.gittner.osmbugs.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow
import org.gittner.osmbugs.model.FixmeError
import org.gittner.osmbugs.model.KeeprightError
import org.gittner.osmbugs.model.OsmNote
import org.gittner.osmbugs.model.OsmoseError

/** Keeps the errors that were downloaded last, so that they are still there after a restart or without a connection */
@Database(
    entities = [OsmNote::class, KeeprightError::class, OsmoseError::class, FixmeError::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun osmNotes(): OsmNoteDao
    abstract fun keepright(): KeeprightDao
    abstract fun osmose(): OsmoseDao
    abstract fun fixme(): FixmeDao
}

@Dao
abstract class OsmNoteDao {
    @Query("SELECT * FROM OsmNote")
    abstract fun observeAll(): Flow<List<OsmNote>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(notes: List<OsmNote>)

    @Query("DELETE FROM OsmNote")
    abstract suspend fun clear()

    @Transaction
    open suspend fun replaceAll(notes: List<OsmNote>) {
        clear()
        insert(notes)
    }
}

@Dao
abstract class KeeprightDao {
    @Query("SELECT * FROM KeeprightError")
    abstract fun observeAll(): Flow<List<KeeprightError>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(errors: List<KeeprightError>)

    @Query("DELETE FROM KeeprightError")
    abstract suspend fun clear()

    @Transaction
    open suspend fun replaceAll(errors: List<KeeprightError>) {
        clear()
        insert(errors)
    }
}

@Dao
abstract class OsmoseDao {
    @Query("SELECT * FROM OsmoseError")
    abstract fun observeAll(): Flow<List<OsmoseError>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(errors: List<OsmoseError>)

    @Delete
    abstract suspend fun delete(error: OsmoseError)

    @Query("DELETE FROM OsmoseError")
    abstract suspend fun clear()

    @Transaction
    open suspend fun replaceAll(errors: List<OsmoseError>) {
        clear()
        insert(errors)
    }
}

@Dao
abstract class FixmeDao {
    @Query("SELECT * FROM FixmeError")
    abstract fun observeAll(): Flow<List<FixmeError>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(errors: List<FixmeError>)

    @Query("DELETE FROM FixmeError")
    abstract suspend fun clear()

    @Transaction
    open suspend fun replaceAll(errors: List<FixmeError>) {
        clear()
        insert(errors)
    }
}
