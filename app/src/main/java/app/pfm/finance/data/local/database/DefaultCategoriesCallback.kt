package app.pfm.finance.data.local.database

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import app.pfm.finance.data.local.entity.CategoryEntity
import app.pfm.finance.domain.model.CategoryType

class DefaultCategoriesCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        DEFAULT_CATEGORIES.forEach { seed ->
            db.execSQL(
                INSERT_CATEGORY_SQL,
                arrayOf<Any>(seed.name, seed.iconName, seed.type.name, ACTIVE_FLAG),
            )
        }
    }

    private data class SeedCategory(
        val name: String,
        val iconName: String,
        val type: CategoryType,
    )

    companion object {
        private const val ACTIVE_FLAG = 1
        private const val INSERT_CATEGORY_SQL =
            "INSERT INTO categories (name, icon_name, type, is_active) VALUES (?, ?, ?, ?)"

        private val DEFAULT_CATEGORIES = listOf(
            SeedCategory("Alimentación", "restaurant", CategoryType.EXPENSE),
            SeedCategory("Transporte", "directions_car", CategoryType.EXPENSE),
            SeedCategory("Vivienda", "home", CategoryType.EXPENSE),
            SeedCategory("Servicios", "bolt", CategoryType.EXPENSE),
            SeedCategory("Salud", "medical_services", CategoryType.EXPENSE),
            SeedCategory("Entretenimiento", "movie", CategoryType.EXPENSE),
            SeedCategory("Otros gastos", "more_horiz", CategoryType.EXPENSE),
            SeedCategory("Sueldo", "payments", CategoryType.INCOME),
            SeedCategory("Ventas", "storefront", CategoryType.INCOME),
            SeedCategory("Bonos", "card_giftcard", CategoryType.INCOME),
            SeedCategory("Otros ingresos", "account_balance_wallet", CategoryType.INCOME),
        )

        fun defaultCategoryEntities(): List<CategoryEntity> = DEFAULT_CATEGORIES.map { seed ->
            CategoryEntity(
                name = seed.name,
                iconName = seed.iconName,
                type = seed.type.name,
                isActive = true,
            )
        }
    }
}
