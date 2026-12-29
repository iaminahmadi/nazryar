import 'package:flutter/material.dart';

import '../models/nazr.dart';
import '../services/notification_service.dart';
import '../services/storage_service.dart';
import '../utils/jalali.dart';
import '../widgets/jalali_date_picker.dart';

class AddEditScreen extends StatefulWidget {
  final Nazr? nazr;

  const AddEditScreen({super.key, this.nazr});

  @override
  State<AddEditScreen> createState() => _AddEditScreenState();
}

class _AddEditScreenState extends State<AddEditScreen> {
  final _formKey = GlobalKey<FormState>();
  late final TextEditingController _title;
  late final TextEditingController _note;
  late String _category;
  late DateTime _dueDate;
  late int _reminderDays;

  bool get _isEdit => widget.nazr != null;

  @override
  void initState() {
    super.initState();
    final n = widget.nazr;
    _title = TextEditingController(text: n?.title ?? '');
    _note = TextEditingController(text: n?.note ?? '');
    _category = n?.category ?? nazrCategories.first;
    _dueDate = n?.dueDate ?? DateTime.now().add(const Duration(days: 1));
    _reminderDays = n?.reminderDays ?? 1;
  }

  @override
  void dispose() {
    _title.dispose();
    _note.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    if (!_formKey.currentState!.validate()) return;
    final now = DateTime.now();
    final existing = widget.nazr;
    final nazr = Nazr(
      id: existing?.id ?? now.microsecondsSinceEpoch.toString(),
      title: _title.text.trim(),
      note: _note.text.trim(),
      category: _category,
      dueDate: _dueDate,
      reminderDays: _reminderDays,
      done: existing?.done ?? false,
      createdAt: existing?.createdAt ?? now,
    );

    final storage = StorageService();
    final items = await storage.load();
    final idx = items.indexWhere((e) => e.id == nazr.id);
    if (idx >= 0) {
      items[idx] = nazr;
    } else {
      items.add(nazr);
    }
    await storage.save(items);
    await NotificationService.instance.scheduleFor(nazr);

    if (!mounted) return;
    Navigator.pop(context, true);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(_isEdit ? 'ویرایش نذر' : 'ثبت نذر جدید'),
      ),
      body: Form(
        key: _formKey,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            TextFormField(
              controller: _title,
              decoration: const InputDecoration(
                labelText: 'عنوان نذر',
                hintText: 'مثلاً نذر شام برای حضرت عباس',
                border: OutlineInputBorder(),
              ),
              validator: (v) =>
                  (v == null || v.trim().isEmpty) ? 'عنوان را وارد کنید' : null,
            ),
            const SizedBox(height: 16),
            DropdownButtonFormField<String>(
              value: _category,
              decoration: const InputDecoration(
                labelText: 'دسته‌بندی',
                border: OutlineInputBorder(),
              ),
              items: nazrCategories
                  .map((c) => DropdownMenuItem(value: c, child: Text(c)))
                  .toList(),
              onChanged: (v) => setState(() => _category = v!),
            ),
            const SizedBox(height: 16),
            InkWell(
              onTap: () async {
                final picked =
                    await pickJalaliDate(context, initial: _dueDate);
                if (picked != null) setState(() => _dueDate = picked);
              },
              child: InputDecorator(
                decoration: const InputDecoration(
                  labelText: 'تاریخ موعد (شمسی)',
                  border: OutlineInputBorder(),
                  suffixIcon: Icon(Icons.calendar_month),
                ),
                child: Text(
                  '${Jalali.format(_dueDate)} — ${faDigits(_dueDate.year)}/${faDigits(_dueDate.month)}/${faDigits(_dueDate.day)}',
                ),
              ),
            ),
            const SizedBox(height: 16),
            DropdownButtonFormField<int>(
              value: _reminderDays,
              decoration: const InputDecoration(
                labelText: 'یادآوری',
                border: OutlineInputBorder(),
              ),
              items: const [0, 1, 2, 3, 5, 7, 10]
                  .map((d) => DropdownMenuItem(
                        value: d,
                        child: Text(d == 0
                            ? 'روز موعد'
                            : '${faDigits(d)} روز قبل'),
                      ))
                  .toList(),
              onChanged: (v) => setState(() => _reminderDays = v!),
            ),
            const SizedBox(height: 16),
            TextFormField(
              controller: _note,
              maxLines: 3,
              decoration: const InputDecoration(
                labelText: 'توضیحات (اختیاری)',
                border: OutlineInputBorder(),
              ),
            ),
            const SizedBox(height: 24),
            FilledButton.icon(
              onPressed: _save,
              icon: const Icon(Icons.check),
              label: const Text('ذخیره'),
            ),
          ],
        ),
      ),
    );
  }
}
