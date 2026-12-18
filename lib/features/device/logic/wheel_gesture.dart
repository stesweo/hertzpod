import 'dart:math' as math;
import 'dart:ui';

enum WheelZone { center, menu, next, previous, playPause }

/// Turns raw touch positions on the click wheel into scroll steps.
///
/// Steps are based only on the angle travelled around the centre, so the
/// result is the same however fast the finger moves and however often the
/// screen samples it.
class WheelGesture {
  WheelGesture({
    required this.diameter,
    required this.centerRadius,
    required this.stepRadians,
    this.slop = 8,
  });

  final double diameter;
  final double centerRadius;
  final double stepRadians;
  final double slop;

  Offset? _down;
  double? _lastAngle;
  double _pending = 0;
  bool _moved = false;

  bool get moved => _moved;
  Offset get _middle => Offset(diameter / 2, diameter / 2);

  WheelZone zoneAt(Offset position) {
    final d = position - _middle;
    if (d.distance <= centerRadius) return WheelZone.center;
    if (d.dx.abs() > d.dy.abs()) {
      return d.dx > 0 ? WheelZone.next : WheelZone.previous;
    }
    return d.dy > 0 ? WheelZone.playPause : WheelZone.menu;
  }

  /// Long presses only belong to the printed buttons themselves. A thumb
  /// resting elsewhere on the ring is about to scroll.
  bool canLongPress(Offset position) {
    final r = diameter / 2;
    final reach = diameter * 0.13;
    switch (zoneAt(position)) {
      case WheelZone.center:
        return true;
      case WheelZone.menu:
        return (position - Offset(r, diameter * 0.1)).distance <= reach;
      case WheelZone.next:
        return (position - Offset(diameter * 0.9, r)).distance <= reach;
      case WheelZone.previous:
        return (position - Offset(diameter * 0.1, r)).distance <= reach;
      case WheelZone.playPause:
        return false;
    }
  }

  void down(Offset position) {
    _down = position;
    _lastAngle = _angle(position);
    _pending = 0;
    _moved = false;
  }

  /// Returns the number of steps to scroll: positive is clockwise.
  int move(Offset position) {
    final start = _down;
    if (start == null) return 0;
    if (!_moved && (position - start).distance > slop) _moved = true;
    if (zoneAt(start) == WheelZone.center) return 0;

    // The angle is meaningless very close to the middle.
    if ((position - _middle).distance < centerRadius * 0.4) {
      _lastAngle = null;
      return 0;
    }
    final angle = _angle(position);
    final last = _lastAngle;
    _lastAngle = angle;
    if (last == null) return 0;

    var delta = angle - last;
    if (delta > math.pi) delta -= 2 * math.pi;
    if (delta < -math.pi) delta += 2 * math.pi;
    _pending += delta;
    if (!_moved) return 0;

    final steps = (_pending / stepRadians).truncate();
    _pending -= steps * stepRadians;
    return steps;
  }

  double _angle(Offset p) => math.atan2(p.dy - _middle.dy, p.dx - _middle.dx);
}
