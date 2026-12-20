package com.surya.diagnostics.data

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PatientEntity::class, LabTestEntity::class, TestParameterEntity::class, InventoryEntity::class],
    version = 11,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun patientDao(): PatientDao
    abstract fun labTestDao(): LabTestDao
    abstract fun testParameterDao(): TestParameterDao
    abstract fun inventoryDao(): InventoryDao

    companion object {
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE patients ADD COLUMN umrNo TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_patients_registeredAt` ON `patients` (`registeredAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_patients_name` ON `patients` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_patients_mobile` ON `patients` (`mobile`)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `inventory` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `itemName` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `stockCount` INTEGER NOT NULL,
                        `unit` TEXT NOT NULL,
                        `lastUpdated` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE lab_tests ADD COLUMN approvedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "surya_diagnostics.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
                .fallbackToDestructiveMigration()
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        db.execSQL("INSERT OR IGNORE INTO sqlite_sequence (name, seq) VALUES ('patients', 63830000)")
                        insertInitialInventory(db)
                    }
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("INSERT OR IGNORE INTO sqlite_sequence (name, seq) VALUES ('patients', 63830000)")
                        val cursor = db.query("SELECT count(*) FROM inventory")
                        if (cursor.moveToFirst() && cursor.getInt(0) == 0) {
                            insertInitialInventory(db)
                        }
                        cursor.close()
                    }
                    
                    private fun insertInitialInventory(db: SupportSQLiteDatabase) {
                        val time = System.currentTimeMillis()
                        val items = listOf(
                            "('PIPETTE STAND-6HOLES-PLASTIC', 'Consumables', 1, 'Pcs', $time)",
                            "('FORMALIN 5LT CAN', 'Consumables', 1, 'Can', $time)",
                            "('SODIUM HYPOCHLORITE SOLUTION-5LTR', 'Consumables', 1, 'Can', $time)",
                            "('GLASS BEAKER 500ML', 'Consumables', 1, 'Pcs', $time)",
                            "('VACCUM TUBES YELLOW GEL TUBES 367956 (PLAIN)', 'Consumables', 100, 'Tubes', $time)",
                            "('FIN PIPETTE F3 FIXED 1000ul', 'Consumables', 1, 'Pcs', $time)",
                            "('FINE PIPETTE -100-1000UL', 'Consumables', 1, 'Pcs', $time)",
                            "('PIPETTE (5 - 50)', 'Consumables', 1, 'Pcs', $time)",
                            "('GLASS TUBE', 'Consumables', 10, 'Pcs', $time)",
                            "('ESR PIPETTES DISPOSABLE LAB TECH', 'Consumables', 100, 'Pcs', $time)",
                            "('TOURNIQUET BELT', 'Consumables', 10, 'Pcs', $time)",
                            "('CEDER WOOD OIL 25ML', 'Consumables', 1, 'Bottle', $time)",
                            "('STORAGE VIALS NO 3M', 'Consumables', 100, 'Pcs', $time)",
                            "('TEST TUBE STAND(3TIER)13MMX31', 'Consumables', 3, 'Pcs', $time)",
                            "('TEST TUBE HOLDER', 'Consumables', 1, 'Pcs', $time)",
                            "('TEST TUBE BRUSH', 'Consumables', 1, 'Pcs', $time)",
                            "('URINE DROPPERS 3ML (100 P)', 'Consumables', 200, 'Pcs', $time)",
                            "('PLASTIC CONTAINER 50ML', 'Consumables', 100, 'Pcs', $time)",
                            "('URINE CONTAINER', 'Consumables', 200, 'Pcs', $time)",
                            "('GREINER VACUTAINER HOLDER', 'Consumables', 5, 'Pcs', $time)",
                            "('BD ECLIP VACUTAINER NEEDLE (368608)', 'Consumables', 100, 'Pcs', $time)",
                            "('THERMAL ROLLER 57MMX2', 'Consumables', 15, 'Pcs', $time)",
                            "('WASH BOTTLE 500ML', 'Consumables', 2, 'Pcs', $time)",
                            "('FILTER PAPER', 'Consumables', 1, 'Pack', $time)",
                            "('ERBA NORM', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('SWABS STICK', 'Consumables', 100, 'Pcs', $time)",
                            "('TIPS WHITE 200U', 'Consumables', 2000, 'Pcs', $time)",
                            "('TIPS WHITE 1ML', 'Consumables', 1000, 'Pcs', $time)",
                            "('ERBA ACT TIME (2X5ML) KIT', 'Coagulation', 1, 'Kit', $time)",
                            "('APTT LIQUICELIN-E', 'Coagulation', 1, 'Kit', $time)",
                            "('UNIPLASTIN 5ML (TULIP)(PACK 1)', 'Coagulation', 1, 'Kit', $time)",
                            "('ERBA PROTIME', 'Coagulation', 1, 'Kit', $time)",
                            "('ERBA CALCIUM OCPC 2X50', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('PHOSPHORUS UV-75 ML-CORAL', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('MAGNESIUM PROTON', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('AMMONIA KIT BIG PROTON BIOLOGICALS 5X5.5ML', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('RFT LTX ERBA (1X10/1X2)', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('ERBA ASO KIT', 'Rapid Cards', 1, 'Kit', $time)",
                            "('CRP KIT', 'Finecare FIA', 1, 'Kit', $time)",
                            "('URIC ACID', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('ALBUMIN 5X50ML 120223 LIQUIXX (ERBA)', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('ERBA LIQUID TOTAL PROTEIN 5X50ML', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('ALKALINE PHOSPHATASE 10X2.2ML (ERBA)', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('SGPT PD ERBA', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('SGOT PD ERBA', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('BILIRUBIN (TOTAL & DIRECT) 4X60ML 120244 LIQUIXX (ERBA)', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('ERBA LIQUIXX UREA BUN 4X24/4X6ML', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('CREATININE 4X60ML (ERBA) 120246 LIQUIXX', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('GLUCOSE LQ ERBA', 'Biochemistry (CHEM-7)', 1, 'Kit', $time)",
                            "('VACCUM FLUORIDE TUBES 367587 BD', 'Consumables', 200, 'Tubes', $time)",
                            "('VACCUM SODIUM CITRATE TUBES 3.2%', 'Consumables', 100, 'Tubes', $time)",
                            "('VACCUM TUBES 367740 ESR BLACK', 'Consumables', 100, 'Tubes', $time)",
                            "('VACCUM TUBE K2 EDTA BD', 'Consumables', 500, 'Tubes', $time)",
                            "('VACCUM CLOT TUBE 367812 BD', 'Consumables', 500, 'Tubes', $time)",
                            "('RIA TEST TUBES', 'Consumables', 500, 'Tubes', $time)",
                            "('MICROSCOPE SLIDES', 'Consumables', 5, 'Boxes', $time)",
                            "('MICRO COVER GLASSES 22X22MM-SQUARE', 'Consumables', 5, 'Boxes', $time)",
                            "('URINE STRIPS (10 PARA SIEMENS)', 'Strips & Pathology', 1, 'Box', $time)",
                            "('SD MALARIA ANTIGEN KIT', 'Rapid Cards', 50, 'Cards', $time)",
                            "('HCG / PREGNANCY TEST CARDS (ACON)', 'Rapid Cards', 10, 'Cards', $time)",
                            "('LEPTOSPIRA IGM SD', 'Rapid Cards', 5, 'Cards', $time)",
                            "('DENGUE CARD (J.MITRA) 10T', 'Rapid Cards', 10, 'Cards', $time)",
                            "('SCRUB TYPHUS CARDS', 'Rapid Cards', 5, 'Cards', $time)",
                            "('VDRL CARDS', 'Rapid Cards', 5, 'Cards', $time)",
                            "('HEPACARD', 'Rapid Cards', 100, 'Cards', $time)",
                            "('HCV TRIDOT', 'Rapid Cards', 100, 'Cards', $time)",
                            "('HIV TRI DOT', 'Rapid Cards', 100, 'Cards', $time)"
                        )
                        
                        items.forEach { item ->
                            db.execSQL("INSERT INTO inventory (itemName, category, stockCount, unit, lastUpdated) VALUES $item")
                        }
                    }
                }).build()

                INSTANCE = instance
                instance
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lab_tests` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `patientId` INTEGER NOT NULL,
                        `testName` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`patientId`) REFERENCES `patients`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_lab_tests_patientId` ON `lab_tests` (`patientId`)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `test_parameters` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `testId` INTEGER NOT NULL,
                        `parameterName` TEXT NOT NULL,
                        `resultValue` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `referenceRange` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`testId`) REFERENCES `lab_tests`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_test_parameters_testId` ON `test_parameters` (`testId`)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE `test_parameters` ADD COLUMN `methodology` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("INSERT OR IGNORE INTO sqlite_sequence (name, seq) VALUES ('patients', 63830000)")
                database.execSQL("UPDATE sqlite_sequence SET seq = 63830000 WHERE name = 'patients' AND seq < 63830000")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE `lab_tests` ADD COLUMN `isApproved` INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
