import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.jar.Manifest

plugins {
	java
	id("xyz.wagyourtail.unimined") version "1.4.1"
}

repositories {
	mavenCentral()
	maven {
		url = uri("https://maven.wagyourtail.xyz/releases")
	}
	maven {
		url = uri("https://repo.spongepowered.org/maven")
	}
	maven {
		url = uri("https://nexus.gtnewhorizons.com/repository/public/")
	}
	// Hosts zone.rong:mixinbooter (the coremod that lets 1.12.2 load the
	// Mixin library into the FML classloader) and the legacy
	// org.spongepowered:mixin builds.
	maven {
		url = uri("https://maven.cleanroommc.com")
	}
	maven {
		url = uri("https://maven.minecraftforge.net")
	}
}

dependencies {
}

// Per-version dependencies live in versions/<mcVersion>/deps.gradle and are
// applied by the stonecutter-generated project for that version.
if (file("deps.gradle").exists()) apply(from = "deps.gradle")

unimined.minecraft {
	version = property("mcVersion").toString()

	mappings {
		// 1.16.5+ ships Mojang's official mappings; 1.12.2 only has
		// SRG/MCP, so use the stable_39 MCP channel there.
		if (stonecutter.eval(stonecutter.current.version, ">=1.17")) {
			mojmap()
		} else {
			mcp("stable", property("mcpMappingVersion").toString())
		}
	}

	minecraftForge {
		loader(property("forgeVersion").toString())
		// 1.12.2 lets Unimined generate the config and its refmap, the
		// modern versions ship the config themselves so that the refmap
		// matches their mixin class names.
		mixinConfig(
			if (stonecutter.eval(stonecutter.current.version, ">=1.17")) "infinitinv.mixins.json"
			else "mixins.infinitinv.json"
		)
	}
}

java {
	// 1.12.2 runs on Java 8, 1.17-1.20 on Java 17 and 1.21+ on Java 21.
	toolchain {
		languageVersion = JavaLanguageVersion.of(
			if (stonecutter.eval(stonecutter.current.version, ">=1.21")) 21
			else if (stonecutter.eval(stonecutter.current.version, ">=1.17")) 17
			else 8
		)
	}
}

// Forge 1.21+'s SecureJarHandler derives an automatic module name from the jar
// filename when the manifest has none. Our archives are named after the MC
// version (e.g. "1.21.1-dev.jar"), which strips to an empty, invalid module
// name and crashes mod discovery. A explicit Automatic-Module-Name avoids that.
tasks.withType(org.gradle.api.tasks.bundling.Jar::class.java).configureEach {
    manifest {
        attributes("Automatic-Module-Name" to "infinitinv")
    }
    // processResources also drops a MANIFEST.MF (for the dev-run union jar);
    // keep the generated one, which additionally carries MixinConfigs.
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// Forge 1.21.1's dev run merges the mod's classes+resources dirs into one
// UnionRelauncher SecureJar. That union has no manifest of its own, so
// SecureJarHandler falls back to the empty union-root file name and mod
// discovery aborts with "Invalid module name: ''". A manifest in the resources
// output gives the union a valid Automatic-Module-Name.
tasks.named<ProcessResources>("processResources") {
    doLast {
        val manifest = destinationDir.resolve("META-INF/MANIFEST.MF")
        manifest.parentFile.mkdirs()
        manifest.writeText("Manifest-Version: 1.0\r\nAutomatic-Module-Name: infinitinv\r\n\r\n")
    }
}

// Forge 1.21+'s secure bootstrap builds the "minecraft" module from a union of
// the merged forge jar and the client-extra jar. UnionFileSystem searches
// client-extra FIRST, so whichever manifest it finds wins. Unimined's
// createClientExtra strips all META-INF, leaving client-extra without a
// manifest; the union then inherits forge's "Automatic-Module-Name:
// net.minecraftforge.forge", misnaming the minecraft module and colliding with
// the real forge module ("Ignoring duplicate module" -> broken layer -> crash).
// Giving client-extra a manifest WITHOUT an Automatic-Module-Name makes the
// union resolve the minecraft module as "minecraft" again. Patch it in place
// before each dev run so a freshly populated cache works too.
if (stonecutter.eval(stonecutter.current.version, ">=1.21")) {
    val mcVer = property("mcVersion").toString()
    tasks.matching { it.name == "runClient" || it.name == "runServer" }.configureEach {
        doFirst {
            val cacheRoot = file("${gradle.gradleUserHomeDir}/caches/unimined")
            if (!cacheRoot.exists()) return@doFirst
            val extras = cacheRoot.walkTopDown()
                .filter { it.isFile && it.name == "client-extra-$mcVer.jar" }
                .toList()
            for (jar in extras) {
                val jf = JarFile(jar)
                val existing = jf.getEntry("META-INF/MANIFEST.MF")
                val hasAmn = existing != null && jf.getInputStream(existing).use {
                    Manifest(it).mainAttributes.getValue("Automatic-Module-Name") != null
                }
                jf.close()
                if (existing != null && !hasAmn) continue
                val tmp = File.createTempFile("client-extra", ".jar")
                JarFile(jar).use { src ->
                    val mf = Manifest()
                    mf.mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
                    JarOutputStream(FileOutputStream(tmp), mf).use { out ->
                        val entries = src.entries()
                        while (entries.hasMoreElements()) {
                            val e = entries.nextElement()
                            if (e.name.equals("META-INF/MANIFEST.MF", true) ||
                                e.name.equals("META-INF/", true)) continue
                            out.putNextEntry(JarEntry(e.name))
                            if (!e.isDirectory) src.getInputStream(e).use { it.copyTo(out) }
                            out.closeEntry()
                        }
                    }
                }
                Files.move(tmp.toPath(), jar.toPath(), StandardCopyOption.REPLACE_EXISTING)
                logger.lifecycle("Patched client-extra manifest (no Automatic-Module-Name): $jar")
            }
        }
    }
}

// The project is set up for several Minecraft versions through Stonecutter.
// Only the versions listed in "readyVersions" are built by default; the other
// version directories are kept in the tree so the porting work stays visible.
// See PORTING.md for what a new version needs.
val readyVersions: List<String> = (project.findProperty("readyVersions") as String? ?: "1.12.2")
    .split(",")
    .map { it.trim() }
    .filter { it.isNotEmpty() }

if (stonecutter.current.version !in readyVersions) {
    logger.lifecycle("Skipping build of ${stonecutter.current.version} (not in readyVersions)")
    tasks.matching {
        it.name in setOf("compileJava", "jar", "remapJar", "assemble", "build")
    }.configureEach {
        enabled = false
    }
}

