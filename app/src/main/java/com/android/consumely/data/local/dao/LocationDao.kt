package com.android.consumely.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.android.consumely.data.local.entity.LocationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationDao {
    @Query("SELECT * FROM locations ORDER BY sortOrder ASC, name ASC")
    fun getAllLocationsFlow(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllLocations(): List<LocationEntity>

    @Upsert
    suspend fun insertAll(locations: List<LocationEntity>)
}
