/// تبدیل تاریخ میلادی و شمسی (جلالی).
class Jalali {
  Jalali._();

  static const monthNames = [
    'فروردین',
    'اردیبهشت',
    'خرداد',
    'تیر',
    'مرداد',
    'شهریور',
    'مهر',
    'آبان',
    'آذر',
    'دی',
    'بهمن',
    'اسفند',
  ];

  static const _gDaysInMonth = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];

  /// میلادی → شمسی: [سال، ماه، روز]
  static List<int> toJalali(int gy, int gm, int gd) {
    final gy2 = gm > 2 ? gy + 1 : gy;
    var days = 355666 +
        365 * gy +
        ((gy2 + 3) ~/ 4) -
        ((gy2 + 99) ~/ 100) +
        ((gy2 + 399) ~/ 400) +
        gd;
    for (var i = 0; i < gm - 1; i++) {
      days += _gDaysInMonth[i];
    }
    var jy = -1595 + 33 * (days ~/ 12053);
    days %= 12053;
    jy += 4 * (days ~/ 1461);
    days %= 1461;
    if (days > 365) {
      jy += (days - 1) ~/ 365;
      days = (days - 1) % 365;
    }
    int jm;
    int jd;
    if (days < 186) {
      jm = 1 + days ~/ 31;
      jd = 1 + days % 31;
    } else {
      jm = 7 + (days - 186) ~/ 30;
      jd = 1 + (days - 186) % 30;
    }
    return [jy, jm, jd];
  }

  /// شمسی → میلادی: [سال، ماه، روز]
  static List<int> toGregorian(int jy, int jm, int jd) {
    jy += 1595;
    var days = -355668 +
        365 * jy +
        (jy ~/ 33) * 8 +
        ((jy % 33) + 3) ~/ 4 +
        jd +
        (jm < 7 ? (jm - 1) * 31 : (jm - 7) * 30 + 186);
    var gy = 400 * (days ~/ 146097);
    days %= 146097;
    if (days > 36524) {
      gy += 100 * ((days - 1) ~/ 36524);
      days = (days - 1) % 36524;
      if (days >= 365) days++;
    }
    gy += 4 * (days ~/ 1461);
    days %= 1461;
    if (days > 365) {
      gy += (days - 1) ~/ 365;
      days = (days - 1) % 365;
    }
    var gd = days + 1;
    final leap = (gy % 4 == 0 && gy % 100 != 0) || gy % 400 == 0;
    final gdm = [31, leap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
    var gm = 1;
    for (final m in gdm) {
      if (gd <= m) break;
      gd -= m;
      gm++;
    }
    return [gy, gm, gd];
  }

  static List<int> fromDateTime(DateTime d) => toJalali(d.year, d.month, d.day);

  static DateTime toDateTime(int jy, int jm, int jd) {
    final g = toGregorian(jy, jm, jd);
    return DateTime(g[0], g[1], g[2]);
  }

  static bool isLeap(int jy) {
    final g = toGregorian(jy, 12, 30);
    final j = toJalali(g[0], g[1], g[2]);
    return j[0] == jy && j[1] == 12 && j[2] == 30;
  }

  static int monthLength(int jy, int jm) {
    if (jm <= 6) return 31;
    if (jm <= 11) return 30;
    return isLeap(jy) ? 30 : 29;
  }

  /// نمایش خوانا مثل «۸ دی ۱۴۰۵»
  static String format(DateTime d) {
    final j = fromDateTime(d);
    return '${faDigits(j[2])} ${monthNames[j[1] - 1]} ${faDigits(j[0])}';
  }
}

String faDigits(int n) {
  const digits = ['۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'];
  return '$n'.split('').map((c) {
    final code = c.codeUnitAt(0) - 48;
    return code >= 0 && code <= 9 ? digits[code] : c;
  }).join();
}

/// تبدیل ارقام انگلیسی متن به فارسی
String faDigitsText(String text) {
  const digits = ['۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'];
  return text.split('').map((c) {
    final code = c.codeUnitAt(0) - 48;
    return code >= 0 && code <= 9 ? digits[code] : c;
  }).join();
}
