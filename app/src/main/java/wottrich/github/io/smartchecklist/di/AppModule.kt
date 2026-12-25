package wottrich.github.io.smartchecklist.di

import wottrich.github.io.smartchecklist.backup.di.backupModule
import wottrich.github.io.smartchecklist.backup.drive.di.driveBackupModule
import wottrich.github.io.smartchecklist.checklist.di.checklistModule
import wottrich.github.io.smartchecklist.coroutines.di.coroutinesModule
import wottrich.github.io.smartchecklist.datasource.injection.databaseModule
import wottrich.github.io.smartchecklist.intent.di.intentExtensionsModule
import wottrich.github.io.smartchecklist.newchecklist.di.newChecklistModule
import wottrich.github.io.smartchecklist.uisupport.di.supportModule

/**
 * @author Wottrich
 * @author wottrich78@gmail.com
 * @since 12/09/2020
 *
 * Copyright © 2020 AndroidSmartCheckList. All rights reserved.
 *
 */

object AppModule {

    val appModule = listOf(
        appDefaultModule,

        //Navigation
        navigationModule,

        //Splash
        splashModule,

        //Features
        featureHomeModules,
        checklistModule,
        taskModule,
        supportModule,
        newChecklistModule,
        backupModule,

        //Backup provider (Google Drive)
        driveBackupModule,

        //Database
        databaseModule,

        //Extensions
        intentExtensionsModule,

        //Domain,
        coroutinesModule
    )

}