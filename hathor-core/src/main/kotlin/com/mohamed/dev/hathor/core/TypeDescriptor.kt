package com.mohamed.dev.hathor.core

import kotlin.reflect.KClass

/**
 * Checked bridge for erased heterogeneous storage and future file decoding.
 * Only non-generic value classes/interfaces are supported: a class token cannot
 * validate erased type arguments such as List<Color>.
 */
class TypeDescriptor<T : Any> private constructor(
    val id: TypeId,
    val name: String,
    private val runtimeType: Class<T>
) {
    fun isValid(value: Any): Boolean = runtimeType.isInstance(value)

    fun requireValue(value: Any): T {
        require(isValid(value)) {
            "Expected a value of type $name but received ${value::class.simpleName}."
        }
        return runtimeType.cast(value)
    }

    companion object {
        fun <T : Any> of(type: KClass<T>, name: String = type.simpleName ?: "value"): TypeDescriptor<T> {
            return of(type, TypeId(name), name)
        }

        fun <T : Any> of(type: KClass<T>, id: TypeId, name: String = id.value): TypeDescriptor<T> {
            val runtimeType = type.javaObjectType
            require(runtimeType.typeParameters.isEmpty() && !runtimeType.isArray) {
                "Generic and array types require element-aware validation; use a dedicated non-generic value type."
            }
            return TypeDescriptor(id, name, runtimeType)
        }
    }
}
