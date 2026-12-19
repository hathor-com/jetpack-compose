package com.mohamed.dev.hathor.format.gradle

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.file.ProjectLayout
import javax.inject.Inject

abstract class HathorFormatExtension @Inject constructor(
    objects: ObjectFactory,
    layout: ProjectLayout
) {
    val sourceDirectory: DirectoryProperty = objects.directoryProperty().convention(
        layout.projectDirectory.dir("src/main/hathor")
    )

    val themeId: Property<String> = objects.property(String::class.java).convention("default")

    internal fun sourceDirectoryProvider(): Provider<org.gradle.api.file.Directory> = sourceDirectory
}
