package com.mohamed.dev.hathor.format

@Target(AnnotationTarget.CLASS, AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.SOURCE)
annotation class HathorComponent(
    val id: String,
    val typeId: String
)

@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.SOURCE)
annotation class HathorProperty(
    val id: String,
    val typeId: String,
    val codecId: String,
    val schemaVersion: Int = 1
)

@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.SOURCE)
annotation class HathorVariable(
    val id: String,
    val typeId: String,
    val codecId: String,
    val schemaVersion: Int = 1
)
