import me.modmuss50.mpp.ReleaseType

plugins {
  id("squaremap.base-conventions")
  id("com.gradleup.shadow")
  id("me.modmuss50.mod-publish-plugin")
}

val platformExt = extensions.create("squaremapPlatform", SquaremapPlatformExtension::class)

decorateVersion()

tasks {
  jar {
    manifest {
      attributes(
        "squaremap-version" to project.version,
        "squaremap-commit" to lastCommitHash(),
        "squaremap-branch" to currentBranch(),
      )
    }
  }
  shadowJar {
    mergeServiceFiles()
    // Needed for mergeServiceFiles to work properly in Shadow 9+
    filesMatching("META-INF/services/**") {
      duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }

    // Bolomap: this fork is GPL-3.0-or-later, and upstream squaremap's MIT notice
    // has to travel with the code it covers, so the jar carries both plus NOTICE.
    // The names are suffixed because dependencies already ship a plain
    // META-INF/LICENSE and META-INF/NOTICE, and Loom's jar nesting rejects a
    // duplicate zip entry outright.
    from(rootProject.projectDir.resolve("LICENSE")) {
      rename(".*", "META-INF/LICENSE_bolomap")
    }
    from(rootProject.projectDir.resolve("LICENSE-squaremap")) {
      rename(".*", "META-INF/LICENSE_${rootProject.name}")
    }
    from(rootProject.projectDir.resolve("NOTICE")) {
      rename(".*", "META-INF/NOTICE_bolomap")
    }
    minimize {
      exclude { it.moduleName.contains("squaremap") }
      exclude(dependency("io.undertow:.*:.*")) // does not like being minimized _or_ relocated (xnio errors)
    }
    dependencies {
      exclude(dependency("com.google.errorprone:.*:.*"))
    }
    listOf(
      "org.owasp.html",
      "org.owasp.shim",
      "org.spongepowered.configurate",
    ).forEach(::reloc)
  }
  val copyJar = register("copyJar", CopyFile::class) {
    fileToCopy = platformExt.productionJar
    destination = platformExt.productionJar.flatMap {
      rootProject.layout.buildDirectory.file("libs/${it.asFile.name}")
    }
  }
  assemble {
    dependsOn(copyJar)
  }
  javadoc {
    enabled = false
  }
}

publishMods.modrinth {
  projectId = "PFb7ZqK6"
  type = ReleaseType.STABLE
  file = platformExt.productionJar
  changelog = releaseNotes
  accessToken = providers.environmentVariable("MODRINTH_TOKEN")
}
