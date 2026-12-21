package org.gittner.osmbugs

import android.content.Context
import androidx.room.Room
import org.gittner.osmbugs.data.ErrorRepository
import org.gittner.osmbugs.data.OsmLogin
import org.gittner.osmbugs.data.SettingsStore
import org.gittner.osmbugs.data.db.AppDatabase
import org.gittner.osmbugs.data.net.FixmeApi
import org.gittner.osmbugs.data.net.KeeprightApi
import org.gittner.osmbugs.data.net.OsmNotesApi
import org.gittner.osmbugs.data.net.OsmoseApi
import org.gittner.osmbugs.data.net.createHttpClient
import org.gittner.osmbugs.ui.MainViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single {
        // The file that the preference library used in version 1
        val context = androidContext()
        SettingsStore(context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE))
    }
    single {
        Room.databaseBuilder(androidContext(), AppDatabase::class.java, "DB")
            // Everything in the database can be downloaded again
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }
    single { createHttpClient() }
    single { OsmLogin(androidContext(), get()) }
    single {
        ErrorRepository(
            notesApi = OsmNotesApi(get()),
            keeprightApi = KeeprightApi(get()),
            osmoseApi = OsmoseApi(get()),
            fixmeApi = FixmeApi(get()),
            database = get(),
            store = get(),
            token = { get<OsmLogin>().token }
        )
    }
    viewModel { MainViewModel(get(), get(), get()) }
}
