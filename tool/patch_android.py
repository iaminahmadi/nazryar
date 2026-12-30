"""پچ کردن پروژه اندروید تولیدشده توسط flutter create برای اپ نذریار."""
import pathlib
import shutil


def _patch_manifest() -> None:
    p = pathlib.Path('android/app/src/main/AndroidManifest.xml')
    s = p.read_text()
    perms = (
        '    <uses-permission android:name="android.permission.INTERNET"/>\n'
        '    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>\n'
        '    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>\n'
        '    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM"/>\n'
    )
    if 'POST_NOTIFICATIONS' not in s:
        s = s.replace('<application', perms + '    <application', 1)
    elif 'android.permission.INTERNET' not in s:
        s = s.replace(
            '<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>',
            '    <uses-permission android:name="android.permission.INTERNET"/>\n'
            '    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>',
            1,
        )

    if 'ScheduledNotificationReceiver' not in s:
        receivers = '''        <receiver android:name="com.dexterous.flutterlocalnotifications.ScheduledNotificationReceiver" android:exported="false" />
        <receiver android:name="com.dexterous.flutterlocalnotifications.ScheduledNotificationBootReceiver" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED"/>
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED"/>
                <action android:name="android.intent.action.QUICKBOOT_POWERON" />
                <action android:name="com.htc.intent.action.QUICKBOOT_POWERON"/>
            </intent-filter>
        </receiver>
'''
        s = s.replace('</application>', receivers + '    </application>', 1)

    s = s.replace('android:label="nazryar"', 'android:label="نذریار"')
    p.write_text(s)


def _patch_icon() -> None:
    """کپی آیکون‌های تولیدشده به پوشه‌های تراکم اندروید"""
    res = pathlib.Path('android/app/src/main/res')
    mapping = {
        'mdpi': 'ic_mdpi.png',
        'hdpi': 'ic_hdpi.png',
        'xhdpi': 'ic_xhdpi.png',
        'xxhdpi': 'ic_xxhdpi.png',
        'xxxhdpi': 'ic_xxxhdpi.png',
    }
    for density, src in mapping.items():
        source = pathlib.Path('assets/icon') / src
        if not source.exists():
            continue
        target_dir = res / f'mipmap-{density}'
        target_dir.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, target_dir / 'ic_launcher.png')


def _patch_signing() -> None:
    """امضا با کلید اختصاصی پروژه (assets/signing/nazryar.p12)"""
    for name in ['android/app/build.gradle', 'android/app/build.gradle.kts']:
        f = pathlib.Path(name)
        if not f.exists():
            continue
        t = f.read_text()
        if 'signingConfigs' in t:
            continue
        kts = name.endswith('.kts')
        if kts:
            block = '''
    signingConfigs {
        create("release") {
            storeFile = file("../../assets/signing/nazryar.p12")
            storePassword = System.getenv("NAZRYAR_STORE_PASSWORD") ?: "NazryarSign2026"
            keyAlias = System.getenv("NAZRYAR_KEY_ALIAS") ?: "nazryar"
            keyPassword = System.getenv("NAZRYAR_KEY_PASSWORD") ?: "NazryarSign2026"
        }
    }
'''
            target = '    buildTypes {'
            t = t.replace(target, block + '\n' + target, 1)
            t = t.replace('release {\n            signingConfig = signingConfigs.getByName("debug")',
                          'release {\n            signingConfig = signingConfigs.getByName("release")')
            t = t.replace('signingConfig = signingConfigs.getByName("debug")',
                          'signingConfig = signingConfigs.getByName("release")')
        else:
            block = '''
    signingConfigs {
        release {
            storeFile file("../../assets/signing/nazryar.p12")
            storePassword System.getenv("NAZRYAR_STORE_PASSWORD") ?: "NazryarSign2026"
            keyAlias System.getenv("NAZRYAR_KEY_ALIAS") ?: "nazryar"
            keyPassword System.getenv("NAZRYAR_KEY_PASSWORD") ?: "NazryarSign2026"
        }
    }
'''
            target = '    buildTypes {'
            t = t.replace(target, block + '\n' + target, 1)
            t = t.replace('signingConfig signingConfigs.debug',
                          'signingConfig signingConfigs.release')
        f.write_text(t)


def _patch_desugaring() -> None:
    """desugaring لازم برای flutter_local_notifications"""
    for name in ['android/app/build.gradle', 'android/app/build.gradle.kts']:
        f = pathlib.Path(name)
        if not f.exists():
            continue
        t = f.read_text()
        if 'desugar_jdk_libs' in t:
            continue
        kts = name.endswith('.kts')
        if kts:
            t = t.replace('compileOptions {',
                          'compileOptions {\n        isCoreLibraryDesugaringEnabled = true', 1)
            dep = '    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")'
        else:
            t = t.replace('compileOptions {',
                          'compileOptions {\n        coreLibraryDesugaringEnabled true', 1)
            dep = "    coreLibraryDesugaring 'com.android.tools:desugar_jdk_libs:2.1.4'"
        if 'dependencies {' in t:
            t = t.replace('dependencies {', 'dependencies {\n' + dep, 1)
        else:
            t = t.rstrip() + '\n\ndependencies {\n' + dep + '\n}\n'
        f.write_text(t)


def _patch_lint() -> None:
    """خاموش‌کردن lint در بیلد ریلیز (باگ lint روی google_sign_in_android)"""
    for name in ['android/app/build.gradle', 'android/app/build.gradle.kts']:
        f = pathlib.Path(name)
        if not f.exists():
            continue
        t = f.read_text()
        if 'checkReleaseBuilds' in t:
            continue
        if name.endswith('.kts'):
            block = ('android {\n    lint {\n        checkReleaseBuilds = false\n'
                     '        abortOnError = false\n    }')
        else:
            block = ('android {\n    lint {\n        checkReleaseBuilds false\n'
                     '        abortOnError false\n    }')
        if 'android {' in t:
            t = t.replace('android {', block, 1)
            f.write_text(t)


def main() -> None:
    _patch_manifest()
    _patch_icon()
    _patch_signing()
    _patch_desugaring()
    _patch_lint()


if __name__ == '__main__':
    main()
