"""پچ کردن پروژه اندروید تولیدشده توسط flutter create برای اپ نذریار."""
import pathlib


def main() -> None:
    p = pathlib.Path('android/app/src/main/AndroidManifest.xml')
    s = p.read_text()
    perms = (
        '    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>\n'
        '    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>\n'
        '    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM"/>\n'
    )
    if 'POST_NOTIFICATIONS' not in s:
        s = s.replace('<application', perms + '    <application', 1)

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

    # desugaring لازم برای flutter_local_notifications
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

if __name__ == '__main__':
    main()
