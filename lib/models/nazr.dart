class Nazr {
  final String id;
  final String title;
  final String note;
  final String category;

  /// تاریخ موعد (فقط سال/ماه/روز مهم است)
  final DateTime dueDate;

  /// چند روز قبل از موعد یادآوری شود (۰ = روز موعد)
  final int reminderDays;
  final bool done;
  final DateTime createdAt;

  const Nazr({
    required this.id,
    required this.title,
    required this.note,
    required this.category,
    required this.dueDate,
    required this.reminderDays,
    required this.done,
    required this.createdAt,
  });

  /// شناسه‌ی عددی یکتا برای نوتیفیکیشن اندروید
  int get notifId {
    final n = int.tryParse(id);
    if (n == null) return id.hashCode & 0x7fffffff;
    return n % 2000000000;
  }

  Nazr copyWith({
    String? title,
    String? note,
    String? category,
    DateTime? dueDate,
    int? reminderDays,
    bool? done,
  }) {
    return Nazr(
      id: id,
      title: title ?? this.title,
      note: note ?? this.note,
      category: category ?? this.category,
      dueDate: dueDate ?? this.dueDate,
      reminderDays: reminderDays ?? this.reminderDays,
      done: done ?? this.done,
      createdAt: createdAt,
    );
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'title': title,
        'note': note,
        'category': category,
        'dueDate':
            '${dueDate.year.toString().padLeft(4, '0')}-${dueDate.month.toString().padLeft(2, '0')}-${dueDate.day.toString().padLeft(2, '0')}',
        'reminderDays': reminderDays,
        'done': done,
        'createdAt': createdAt.toIso8601String(),
      };

  factory Nazr.fromJson(Map<String, dynamic> json) {
    final dueParts = (json['dueDate'] as String? ?? '').split('-');
    DateTime due;
    if (dueParts.length == 3) {
      due = DateTime(
        int.tryParse(dueParts[0]) ?? DateTime.now().year,
        int.tryParse(dueParts[1]) ?? 1,
        int.tryParse(dueParts[2]) ?? 1,
      );
    } else {
      due = DateTime.now();
    }
    return Nazr(
      id: json['id'] as String? ?? '',
      title: json['title'] as String? ?? '',
      note: json['note'] as String? ?? '',
      category: json['category'] as String? ?? 'سایر',
      dueDate: due,
      reminderDays: (json['reminderDays'] as num?)?.toInt() ?? 1,
      done: json['done'] as bool? ?? false,
      createdAt:
          DateTime.tryParse(json['createdAt'] as String? ?? '') ?? DateTime.now(),
    );
  }
}

/// دسته‌بندی‌های نذر
const nazrCategories = [
  'نذر مالی',
  'نذر غذا',
  'کار خیر',
  'زیارت',
  'سلامتی',
  'سایر',
];
