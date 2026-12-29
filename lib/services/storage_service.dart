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
}
