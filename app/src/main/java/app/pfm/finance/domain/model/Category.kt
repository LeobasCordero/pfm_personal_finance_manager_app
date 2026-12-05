package app.pfm.finance.domain.model

data class Category(
    val id: Long = 0L,
    val name: String,
    val iconName: String,
    val type: CategoryType,
    val isActive: Boolean = true,
)
