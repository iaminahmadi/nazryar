import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:timezone/data/latest_all.dart' as tzdata;
import 'package:timezone/timezone.dart' as tz;

import '../models/nazr.dart';
import '../utils/jalali.dart';

class NotificationService {
  NotificationService._();

  static final NotificationService instance = NotificationService._();

  final FlutterLocalNotificationsPlugin _plugin =
      FlutterLocalNotificationsPlugin();

  bool _initialized = false;

  Future<void> init() async {
    if (_initialized) return;
    try {
      tzdata.initializeTimeZones();
      const android = AndroidInitializationSettings('@mipmap/ic_launcher');
      const settings = InitializationSettings(android: android);
      await _plugin.initialize(settings);
    } catch (_) {
      // اگر مقداردهی ناموفق بود، اپ باید بدون نوتیفیکیشن کار کند.
    }
    _initialized = true;
  }

  Future<void> requestPermission() async {
    try {
      final android = _plugin.resolvePlatformSpecificImplementation<
          AndroidFlutterLocalNotificationsPlugin>();
      await android?.requestNotificationsPermission();
    } catch (_) {}
  }

  NotificationDetails get _details => const NotificationDetails(
        android: AndroidNotificationDetails(
          'nazr_reminders',
          'یادآوری نذرها',
          channelDescription: 'یادآوری پیش از موعد نذر',
          importance: Importance.max,
          priority: Priority.high,
        ),
      );

  /// زمان یادآوری: ساعت ۹ صبح، [nazr.reminderDays] روز قبل از موعد
  DateTime reminderTime(Nazr nazr) {
    final due = nazr.dueDate;
    return DateTime(due.year, due.month, due.day, 9, 0)
        .subtract(Duration(days: nazr.reminderDays));
  }

  Future<void> scheduleFor(Nazr nazr) async {
    await cancelFor(nazr);
    if (nazr.done) return;
    final when = reminderTime(nazr);
    if (!when.isAfter(DateTime.now())) return;
    try {
      final scheduled = tz.TZDateTime.from(when, tz.local);
      final body = nazr.reminderDays == 0
          ? 'امروز موعد نذر «${nazr.title}» است.'
          : '${faDigits(nazr.reminderDays)} روز تا موعد نذر «${nazr.title}» — ${Jalali.format(nazr.dueDate)}';
      await _plugin.zonedSchedule(
        nazr.notifId,
        'یادآوری نذر',
        body,
        scheduled,
        _details,
        uiLocalNotificationDateInterpretation:
            UILocalNotificationDateInterpretation.absoluteTime,
        androidScheduleMode: AndroidScheduleMode.inexactAllowWhileIdle,
        payload: nazr.id,
      );
    } catch (_) {}
  }

  Future<void> cancelFor(Nazr nazr) async {
    try {
      await _plugin.cancel(nazr.notifId);
    } catch (_) {}
  }
}
