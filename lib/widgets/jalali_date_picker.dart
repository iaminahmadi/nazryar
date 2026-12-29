import 'package:flutter/material.dart';

import '../utils/jalali.dart';

/// انتخابگر تاریخ شمسی (سال / ماه / روز) به صورت دیالوگ.
Future<DateTime?> pickJalaliDate(
  BuildContext context, {
  required DateTime initial,
}) async {
  final start = Jalali.fromDateTime(initial);
  var year = start[0];
  var month = start[1];
  var day = start[2];
  final years = List.generate(11, (i) => 1400 + i);

  final result = await showDialog<DateTime>(
    context: context,
    builder: (ctx) {
      return StatefulBuilder(
        builder: (ctx, setState) {
          final maxDay = Jalali.monthLength(year, month);
          if (day > maxDay) day = maxDay;
          return AlertDialog(
            title: const Text('انتخاب تاریخ'),
            content: Directionality(
              textDirection: TextDirection.rtl,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: DropdownButtonFormField<int>(
                          value: year,
                          decoration: const InputDecoration(labelText: 'سال'),
                          items: years
                              .map((y) => DropdownMenuItem(
                                    value: y,
                                    child: Text(faDigits(y)),
                                  ))
                              .toList(),
                          onChanged: (v) => setState(() => year = v!),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        flex: 2,
                        child: DropdownButtonFormField<int>(
                          value: month,
                          decoration: const InputDecoration(labelText: 'ماه'),
                          items: List.generate(12, (i) => i + 1)
                              .map((m) => DropdownMenuItem(
                                    value: m,
                                    child: Text(Jalali.monthNames[m - 1]),
                                  ))
                              .toList(),
                          onChanged: (v) => setState(() => month = v!),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  DropdownButtonFormField<int>(
                    value: day,
                    decoration: const InputDecoration(labelText: 'روز'),
                    items: List.generate(maxDay, (i) => i + 1)
                        .map((d) => DropdownMenuItem(
                              value: d,
                              child: Text(faDigits(d)),
                            ))
                        .toList(),
                    onChanged: (v) => setState(() => day = v!),
                  ),
                ],
              ),
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(ctx),
                child: const Text('انصراف'),
              ),
              FilledButton(
                onPressed: () =>
                    Navigator.pop(ctx, Jalali.toDateTime(year, month, day)),
                child: const Text('تایید'),
              ),
            ],
          );
        },
      );
    },
  );
  return result;
}
