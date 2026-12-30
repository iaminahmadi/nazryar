import 'package:flutter/material.dart';

import '../models/nazr.dart';
import '../services/notification_service.dart';
import '../services/storage_service.dart';
import '../utils/jalali.dart';
import 'add_edit_screen.dart';
import 'backup_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  final _storage = StorageService();
  List<Nazr> _items = [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _reload();
  }

  Future<void> _reload() async {
    final items = await _storage.load();
    items.sort((a, b) {
      if (a.done != b.done) return a.done ? 1 : -1;
      return a.dueDate.compareTo(b.dueDate);
    });
    if (!mounted) return;
    setState(() {
      _items = items;
      _loading = false;
    });
  }

  Future<void> _openForm([Nazr? nazr]) async {
    final saved = await Navigator.push<bool>(
      context,
      MaterialPageRoute(builder: (_) => AddEditScreen(nazr: nazr)),
    );
    if (saved == true) _reload();
  }

  Future<void> _toggleDone(Nazr nazr) async {
    final updated = nazr.copyWith(done: !nazr.done);
    final items = await _storage.load();
    final idx = items.indexWhere((e) => e.id == nazr.id);
    if (idx >= 0) items[idx] = updated;
    await _storage.save(items);
    if (updated.done) {
      await NotificationService.instance.cancelFor(updated);
    } else {
      await NotificationService.instance.scheduleFor(updated);
    }
    _reload();
  }

  Future<void> _delete(Nazr nazr) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('حذف نذر'),
        content: Text('نذر «${nazr.title}» حذف شود؟'),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('انصراف'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('حذف'),
          ),
        ],
      ),
    );
    if (ok != true) return;
    final items = await _storage.load();
    items.removeWhere((e) => e.id == nazr.id);
    await _storage.save(items);
    await NotificationService.instance.cancelFor(nazr);
    _reload();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('نذریار'),
        centerTitle: true,
        actions: [
          IconButton(
            tooltip: 'پشتیبان‌گیری',
            icon: const Icon(Icons.cloud_outlined),
            onPressed: () async {
              await Navigator.push<bool>(
                context,
                MaterialPageRoute(builder: (_) => const BackupScreen()),
              );
              _reload();
            },
          ),
        ],
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : _items.isEmpty
              ? const Center(
                  child: Padding(
                    padding: EdgeInsets.all(32),
                    child: Text(
                      'هنوز نذری ثبت نشده.\nبا دکمه + نذر جدید اضافه کنید.',
                      textAlign: TextAlign.center,
                      style: TextStyle(fontSize: 16),
                    ),
                  ),
                )
              : ListView.separated(
                  padding: const EdgeInsets.fromLTRB(12, 12, 12, 96),
                  itemCount: _items.length,
                  separatorBuilder: (_, __) => const SizedBox(height: 8),
                  itemBuilder: (ctx, i) => _tile(_items[i]),
                ),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () => _openForm(),
        icon: const Icon(Icons.add),
        label: const Text('نذر جدید'),
      ),
    );
  }

  Widget _tile(Nazr nazr) {
    final daysLeft = DateTime(nazr.dueDate.year, nazr.dueDate.month,
            nazr.dueDate.day)
        .difference(DateTime(DateTime.now().year, DateTime.now().month,
            DateTime.now().day))
        .inDays;
    final status = nazr.done
        ? 'انجام شد'
        : daysLeft < 0
            ? 'گذشته'
            : daysLeft == 0
                ? 'امروز'
                : '${faDigits(daysLeft)} روز مانده';

    return Card(
      child: ListTile(
        leading: Checkbox(
          value: nazr.done,
          onChanged: (_) => _toggleDone(nazr),
        ),
        title: Text(
          nazr.title,
          style: TextStyle(
            decoration: nazr.done ? TextDecoration.lineThrough : null,
          ),
        ),
        subtitle: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const SizedBox(height: 4),
            Text('${nazr.category} • ${Jalali.format(nazr.dueDate)} • $status'),
            if (nazr.note.isNotEmpty) Text(nazr.note),
          ],
        ),
        trailing: PopupMenuButton<String>(
          onSelected: (v) {
            if (v == 'edit') _openForm(nazr);
            if (v == 'delete') _delete(nazr);
          },
          itemBuilder: (_) => const [
            PopupMenuItem(value: 'edit', child: Text('ویرایش')),
            PopupMenuItem(value: 'delete', child: Text('حذف')),
          ],
        ),
      ),
    );
  }
}
