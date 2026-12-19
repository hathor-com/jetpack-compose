package com.mohamed.dev.hathor.format

object HathorCatalogRuntime {
    private const val SERVICE_PATH = "META-INF/services/com.mohamed.dev.hathor.format.HathorCatalogFragment"

    fun loadFragments(classLoader: ClassLoader = Thread.currentThread().contextClassLoader): List<HathorCatalogFragment> {
        val names = classLoader.getResources(SERVICE_PATH).asSequence()
            .flatMap { resource -> resource.readText().lineSequence().toList() }
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
        return names.map { name ->
            val type = Class.forName(name, true, classLoader)
            val instance = runCatching { type.getField("INSTANCE").get(null) }
                .getOrElse { type.getDeclaredConstructor().newInstance() }
            instance as? HathorCatalogFragment
                ?: throw IllegalArgumentException("Catalog fragment '$name' has the wrong type.")
        }.toList()
    }
}
