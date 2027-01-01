plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Repositório de onde o app baixa as novas versões (no GitHub Actions, o próprio repositório).
val repoDoApp = providers.environmentVariable("GITHUB_REPOSITORY").getOrElse("pascoalltech/ptech-finance-control")

// Chave de assinatura fixa. Vem dos segredos do GitHub; nunca fica no código.
val arquivoDaChave = providers.environmentVariable("FC_KEYSTORE").orNull
val senhaDaChave = providers.environmentVariable("FC_KEYSTORE_SENHA").orNull

android {
    namespace = "br.pascoalltech.financecontrol"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.pascoalltech.financecontrol"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.2.0"
        buildConfigField("String", "URL_VERSAO", "\"https://github.com/$repoDoApp/releases/latest/download/versao.json\"")
    }

    signingConfigs {
        if (arquivoDaChave != null) create("fixa") {
            storeFile = file(arquivoDaChave)
            storePassword = senhaDaChave
            keyAlias = "finance-control"
            keyPassword = senhaDaChave
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Sem a chave fixa, sai assinado para teste e não serve para publicar.
            signingConfig = signingConfigs.findByName("fixa") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "3g"
            // Os prints das telas (Robolectric) só rodam com -Ptelas
            if (!project.hasProperty("telas")) it.exclude("**/TelasTest*")
            it.systemProperty("telas.dir", rootProject.file("telas").absolutePath)
        }
    }
}

ksp {
    // Histórico do banco: toda mudança de tabela exige nova versão e migração.
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.biometric:biometric:1.1.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
}
