import 'dart:convert';

import 'package:google_sign_in/google_sign_in.dart';
import 'package:http/http.dart' as http;

import '../config.dart';

/// خطای نیاز به ورود دوباره با حساب گوگل
class DriveSignInRequired implements Exception {
  @override
  String toString() => 'ورود با حساب گوگل لازم است.';
}

class RemoteBackup {
  final String fileId;
  final DateTime modifiedTime;
  final int size;

  const RemoteBackup({
    required this.fileId,
    required this.modifiedTime,
    required this.size,
  });
}

/// پشتیبان‌گیری و بازیابی روی Google Drive (پوشه‌ی مخفی appDataFolder)
class DriveBackupService {
  DriveBackupService._();
  static final DriveBackupService instance = DriveBackupService._();

  static const String scope = 'https://www.googleapis.com/auth/drive.appdata';
  static const String fileName = 'nazryar_backup.json';
  static const String _api = 'https://www.googleapis.com/drive/v3/files';
  static const String _upload = 'https://www.googleapis.com/upload/drive/v3/files';

  static bool get isConfigured => googleServerClientId.trim().isNotEmpty;

  final GoogleSignIn _gsi = GoogleSignIn(
    scopes: const [scope],
    serverClientId: isConfigured ? googleServerClientId.trim() : null,
  );

  /// حساب واردشده بدون نمایش پنجره‌ی انتخاب حساب (null اگر وارد نشده باشد)
  Future<GoogleSignInAccount?> silentAccount() async {
    if (!isConfigured) return null;
    try {
      return await _gsi.signInSilently();
    } catch (_) {
      return null;
    }
  }

  /// ورود تعاملی با گوگل
  Future<GoogleSignInAccount?> signIn() async {
    if (!isConfigured) return null;
    try {
      return await _gsi.signIn();
    } catch (_) {
      return null;
    }
  }

  Future<void> signOut() async {
    try {
      await _gsi.signOut();
    } catch (_) {
      // ignore
    }
  }

  Future<String> _accessToken() async {
    final acc = await silentAccount();
    if (acc == null) throw DriveSignInRequired();
    final auth = await acc.authentication;
    final token = auth.accessToken;
    if (token == null) throw DriveSignInRequired();
    return token;
  }

  Future<String?> _findFileId(String token) async {
    final q = Uri.encodeQueryComponent("name='$fileName' and trashed=false");
    final uri = Uri.parse(
        '$_api?spaces=appDataFolder&q=$q&fields=files(id)&orderBy=modifiedTime desc');
    final res = await http.get(uri, headers: {'Authorization': 'Bearer $token'});
    if (res.statusCode == 401) throw DriveSignInRequired();
    if (res.statusCode != 200) {
      throw Exception('خطای گوگل‌درایو (${res.statusCode})');
    }
    final files = (jsonDecode(res.body)['files'] as List?) ?? const [];
    if (files.isEmpty) return null;
    return (files.first as Map<String, dynamic>)['id'] as String?;
  }

  /// آخرین پشتیبان موجود روی درایو (null اگر پشتیبانی نباشد)
  Future<RemoteBackup?> info() async {
    final token = await _accessToken();
    final q = Uri.encodeQueryComponent("name='$fileName' and trashed=false");
    final uri = Uri.parse(
        '$_api?spaces=appDataFolder&q=$q&fields=files(id,modifiedTime,size)&orderBy=modifiedTime desc');
    final res = await http.get(uri, headers: {'Authorization': 'Bearer $token'});
    if (res.statusCode == 401) throw DriveSignInRequired();
    if (res.statusCode != 200) {
      throw Exception('خطای گوگل‌درایو (${res.statusCode})');
    }
    final files = (jsonDecode(res.body)['files'] as List?) ?? const [];
    if (files.isEmpty) return null;
    final f = files.first as Map<String, dynamic>;
    return RemoteBackup(
      fileId: f['id'] as String,
      modifiedTime:
          DateTime.tryParse(f['modifiedTime'] as String? ?? '')?.toLocal() ??
              DateTime.now(),
      size: int.tryParse('${f['size'] ?? 0}') ?? 0,
    );
  }

  /// آپلود متن پشتیبان (JSON) روی درایو
  Future<void> upload(String jsonText) async {
    final token = await _accessToken();
    final id = await _findFileId(token);
    if (id == null) {
      final boundary = 'nazryar_${DateTime.now().microsecondsSinceEpoch}';
      final meta = jsonEncode({
        'name': fileName,
        'parents': ['appDataFolder'],
      });
      final body = '--$boundary\r\n'
          'Content-Type: application/json; charset=UTF-8\r\n\r\n'
          '$meta\r\n'
          '--$boundary\r\n'
          'Content-Type: application/json\r\n\r\n'
          '$jsonText\r\n'
          '--$boundary--';
      final res = await http.post(
        Uri.parse('$_upload?uploadType=multipart'),
        headers: {
          'Authorization': 'Bearer $token',
          'Content-Type': 'multipart/related; boundary=$boundary',
        },
        body: utf8.encode(body),
      );
      if (res.statusCode == 401) throw DriveSignInRequired();
      if (res.statusCode != 200 && res.statusCode != 201) {
        throw Exception('خطای گوگل‌درایو (${res.statusCode})');
      }
    } else {
      final res = await http.patch(
        Uri.parse('$_upload/$id?uploadType=media'),
        headers: {
          'Authorization': 'Bearer $token',
          'Content-Type': 'application/json; charset=UTF-8',
        },
        body: utf8.encode(jsonText),
      );
      if (res.statusCode == 401) throw DriveSignInRequired();
      if (res.statusCode != 200 && res.statusCode != 201) {
        throw Exception('خطای گوگل‌درایو (${res.statusCode})');
      }
    }
  }

  /// دانلود متن پشتیبان از درایو (null اگر پشتیبانی نباشد)
  Future<String?> download() async {
    final token = await _accessToken();
    final id = await _findFileId(token);
    if (id == null) return null;
    final res = await http.get(
      Uri.parse('$_api/$id?alt=media'),
      headers: {'Authorization': 'Bearer $token'},
    );
    if (res.statusCode == 401) throw DriveSignInRequired();
    if (res.statusCode != 200) {
      throw Exception('خطای گوگل‌درایو (${res.statusCode})');
    }
    return utf8.decode(res.bodyBytes);
  }
}
