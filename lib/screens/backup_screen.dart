import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../config.dart';
import '../services/backup_service.dart';
import '../services/notification_service.dart';
import '../services/storage_service.dart';
import '../utils/jalali.dart';

class BackupScreen extends StatefulWidget {
  const BackupScreen({super.key});

  @override
  State<BackupScreen> createState() => _BackupScreenState();
}

class _BackupScreenState extends State<BackupScreen> {
  final _storage = StorageService();
  final _drive = DriveBackupService.instance;

  bool _busy = false;
  String? _accountEmail;
  RemoteBackup? _remote;

  @override
  void initState() {
    super.initState();
    _refresh();
  }

  Future<void> _refresh() async {
    if (!DriveBackupService.isConfigured) return;
    try {
      final acc = await _drive.silentAccount();
      if (!mounted) return;
      setState(() => _accountEmail = acc?.email);
      if (acc != null) {
        final info = await _drive.info();
        if (!mounted) return;
        setState(() => _remote = info);
      }
    } catch (_) {
      // ignore
    }
  }

  void _toast(String msg) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg)));
  }

  Future<void> _run(Future<void> Function() task) async {
    if (_busy) return;
    setState(() => _busy = true);
    try {
      await task();
    } on DriveSignInRequired {
      _toast('برای این کار با حساب گوگل وارد شوید.');
    } catch (e) {
      _toast('خطا: $e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _signIn() async {
    final acc = await _drive.signIn();
    if (acc == null) {
      _toast('ورود انجام نشد یا تنظیمات گوگل کامل نیست.');
      return;
    }
    if (!mounted) return;
    setState(() => _accountEmail = acc.email);
    await _refresh();
  }

  Future<void> _upload() async {
    await _run(() async {
      if (await _drive.silentAccount() == null) {
        await _signIn();
        if (await _drive.silentAccount() == null) return;
      }
      await _drive.upload(await _storage.exportJson());
      await _refresh();
      _toast('پشتیبان روی گوگل‌درایو ذخیره شد.');
    });
  }

  Future<void> _download() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('بازیابی از گوگل‌درایو'),
        content: const Text(
          'نذرهای پشتیبان به فهرست فعلی اضافه می‌شوند (نذرهای فعلی پاک نمی‌شوند). ادامه؟',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('انصراف'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('بازیابی'),
          ),
        ],
      ),
    );
    if (ok != true) return;

    await _run(() async {
      if (await _drive.silentAccount() == null) {
        await _signIn();
        if (await _drive.silentAccount() == null) return;
      }
      final text = await _drive.download();
      if (text == null) {
        _toast('روی درایو پشتیبانی پیدا نشد.');
        return;
      }
      final n = await _storage.importJson(text);
      await _rescheduleAll();
      _toast('${faDigits(n)} نذر بازیابی شد.');
      if (mounted) Navigator.pop(context, true);
    });
  }

  Future<void> _rescheduleAll() async {
    try {
      final items = await _storage.load();
      for (final item in items) {
        if (item.done) {
          await NotificationService.instance.cancelFor(item);
        } else {
          await NotificationService.instance.scheduleFor(item);
        }
      }
    } catch (_) {
      // ignore
    }
  }

  Future<void> _copyBackup() async {
    final text = await _storage.exportJson();
    await Clipboard.setData(ClipboardData(text: text));
    _toast('متن پشتیبان کپی شد.');
  }

  Future<void> _pasteRestore() async {
    final ctrl = TextEditingController();
    final text = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('بازیابی از متن'),
        content: TextField(
          controller: ctrl,
          maxLines: 6,
          decoration: const InputDecoration(
            hintText: 'متن پشتیبان را اینجا بچسبانید',
            border: OutlineInputBorder(),
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx),
            child: const Text('انصراف'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, ctrl.text),
            child: const Text('بازیابی'),
          ),
        ],
      ),
    );
    if (text == null || text.trim().isEmpty) return;
    await _run(() async {
      try {
        final n = await _storage.importJson(text.trim());
        await _rescheduleAll();
        _toast('${faDigits(n)} نذر بازیابی شد.');
        if (mounted) Navigator.pop(context, true);
      } catch (_) {
        _toast('متن پشتیبان معتبر نیست.');
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    final configured = DriveBackupService.isConfigured;
    return Scaffold(
      appBar: AppBar(title: const Text('پشتیبان‌گیری')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Row(
                    children: [
                      Icon(Icons.cloud_outlined),
                      SizedBox(width: 8),
                      Text(
                        'پشتیبان روی گوگل‌درایو',
                        style: TextStyle(fontWeight: FontWeight.bold),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  if (!configured)
                    Text(
                      'این قابلیت هنوز فعال نشده است.\n'
                      'برای فعال‌سازی، شناسه‌ی OAuth (Google Cloud Console) باید در تنظیمات اپ قرار گیرد.',
                      style: TextStyle(
                        color: Theme.of(context).colorScheme.error,
                      ),
                    )
                  else ...[
                    Text(_accountEmail == null
                        ? 'حساب گوگل وصل نیست.'
                        : 'حساب: $_accountEmail'),
                    if (_remote != null)
                      Padding(
                        padding: const EdgeInsets.only(top: 6),
                        child: Text(
                          'آخرین پشتیبان: ${Jalali.format(_remote!.modifiedTime)}'
                          ' — ${faDigitsText((_remote!.size / 1024).toStringAsFixed(1))} کیلوبایت',
                        ),
                      )
                    else
                      const Padding(
                        padding: EdgeInsets.only(top: 6),
                        child: Text('هنوز پشتیبانی ذخیره نشده است.'),
                      ),
                    const SizedBox(height: 12),
                    Wrap(
                      spacing: 8,
                      runSpacing: 8,
                      children: [
                        if (_accountEmail == null)
                          OutlinedButton.icon(
                            onPressed: _busy ? null : _signIn,
                            icon: const Icon(Icons.login),
                            label: const Text('ورود با گوگل'),
                          ),
                        FilledButton.icon(
                          onPressed: _busy ? null : _upload,
                          icon: const Icon(Icons.cloud_upload_outlined),
                          label: const Text('ذخیره‌ی پشتیبان'),
                        ),
                        OutlinedButton.icon(
                          onPressed: _busy ? null : _download,
                          icon: const Icon(Icons.cloud_download_outlined),
                          label: const Text('بازیابی'),
                        ),
                      ],
                    ),
                  ],
                ],
              ),
            ),
          ),
          const SizedBox(height: 12),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Row(
                    children: [
                      Icon(Icons.description_outlined),
                      SizedBox(width: 8),
                      Text(
                        'پشتیبان متنی (بدون اینترنت)',
                        style: TextStyle(fontWeight: FontWeight.bold),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      FilledButton.tonalIcon(
                        onPressed: _busy ? null : _copyBackup,
                        icon: const Icon(Icons.copy),
                        label: const Text('کپی متن پشتیبان'),
                      ),
                      OutlinedButton.icon(
                        onPressed: _busy ? null : _pasteRestore,
                        icon: const Icon(Icons.paste),
                        label: const Text('بازیابی از متن'),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ),
          if (_busy)
            const Padding(
              padding: EdgeInsets.all(24),
              child: Center(child: CircularProgressIndicator()),
            ),
        ],
      ),
    );
  }
}

/// مقدار دلخواه برای نمایش در صورت نیاز (جلوگیری از حذف import استفاده‌نشده)
// ignore: unused_element
String _jsonPretty(Object o) => const JsonEncoder.withIndent('  ').convert(o);
