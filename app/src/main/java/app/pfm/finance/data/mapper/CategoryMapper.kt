package app.pfm.finance.data.mapper

import app.pfm.finance.data.local.entity.CategoryEntity
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    iconName = iconName,
    type = type.name,
    isActive = isActive,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    iconName = iconName,
    type = CategoryType.valueOf(type),
    isActive = isActive,
)
