import 'dart:convert';

import 'package:shared_preferences/shared_preferences.dart';

import '../models/nazr.dart';

class StorageService {
  static const _key = 'nazrs_v1';

  Future<List<Nazr>> load() async {
    try {
      final prefs = await SharedPreferences.getInstance();
      final raw = prefs.getStringList(_key) ?? const [];
      return raw
          .map((e) => Nazr.fromJson(jsonDecode(e) as Map<String, dynamic>))
          .toList();
    } catch (_) {
      return [];
    }
  }

  Future<void> save(List<Nazr> items) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList(
      _key,
      items.map((e) => jsonEncode(e.toJson())).toList(),
    );
  }

  /// خروجی JSON از همه‌ی نذرها (برای پشتیبان‌گیری)
  Future<String> exportJson() async {
    final items = await load();
    return const JsonEncoder.withIndent('  ').convert({
      'app': 'nazryar',
      'version': 1,
      'exportedAt': DateTime.now().toIso8601String(),
      'items': items.map((e) => e.toJson()).toList(),
    });
  }

  /// بازگردانی از متن JSON پشتیبان؛ تعداد نذرهای بازگردانی‌شده را برمی‌گرداند
  Future<int> importJson(String text) async {
    final data = jsonDecode(text);
    final raw = data is Map && data['items'] is List
        ? data['items'] as List
        : (data is List ? data : throw const FormatException('فایل پشتیبان معتبر نیست'));
    final incoming = raw
        .whereType<Map>()
        .map((e) => Nazr.fromJson(Map<String, dynamic>.from(e)))
        .where((e) => e.id.isNotEmpty && e.title.isNotEmpty)
        .toList();

    final current = await load();
    final byId = {for (final n in current) n.id: n};
    for (final n in incoming) {
      // جدیدترها فقط اگر وجود نداشته باشند اضافه می‌شوند (بدون از دست رفتن داده‌ی فعلی)
      byId.putIfAbsent(n.id, () => n);
    }
    await save(byId.values.toList());
    return incoming.length;
  }
}
