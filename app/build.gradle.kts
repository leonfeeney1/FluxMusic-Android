plugins{id("com.android.application");id("org.jetbrains.kotlin.android");id("org.jetbrains.kotlin.plugin.compose")}
android{namespace="me.starford.fluxmusic";compileSdk=34
 defaultConfig{applicationId="me.starford.fluxmusic";minSdk=21;targetSdk=34;versionCode=5;versionName="1.1.1"}
 // v1 (JAR) signing too: Android 5/6 (API 21-23) reject v2-only APKs as "package invalid"
 signingConfigs{getByName("debug"){enableV1Signing=false;enableV2Signing=true;enableV3Signing=true}}
 buildTypes{release{isMinifyEnabled=false;signingConfig=signingConfigs.getByName("debug")}}
 compileOptions{sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions{jvmTarget="17"};buildFeatures{compose=true}}
dependencies{
 val bom=platform("androidx.compose:compose-bom:2024.09.03");implementation(bom);androidTestImplementation(bom)
 implementation("androidx.core:core-ktx:1.13.1");implementation("androidx.activity:activity-compose:1.9.2")
 implementation("androidx.compose.ui:ui");implementation("androidx.compose.ui:ui-graphics");implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("androidx.media3:media3-exoplayer:1.4.1");implementation("androidx.media3:media3-session:1.4.1");implementation("androidx.media3:media3-ui:1.4.1")
 implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4");implementation("androidx.datastore:datastore-preferences:1.1.1")
 testImplementation("junit:junit:4.13.2")}
