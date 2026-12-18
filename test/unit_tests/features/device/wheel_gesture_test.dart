import 'dart:math' as math;
import 'dart:ui';

import 'package:classipod/features/device/logic/wheel_gesture.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  WheelGesture wheel() =>
      WheelGesture(diameter: 300, centerRadius: 55, stepRadians: math.pi / 10);
  Offset at(double radians) =>
      Offset(150 + 115 * math.cos(radians), 150 + 115 * math.sin(radians));

  int turn(WheelGesture g, double from, double to, int samples) {
    g.down(at(from));
    var steps = 0;
    for (var i = 1; i <= samples; i++) {
      steps += g.move(at(from + (to - from) * i / samples));
    }
    return steps;
  }

  test('a very slow turn scrolls as far as a fast one', () {
    const to = math.pi + 0.01;
    expect(turn(wheel(), 0, to, 4), 10);
    expect(turn(wheel(), 0, to, 2000), 10);
  });

  test('anticlockwise scrolls backwards', () {
    expect(turn(wheel(), 0, -math.pi - 0.01, 200), -10);
  });

  test('crossing the atan2 seam does not jump', () {
    expect(turn(wheel(), math.pi - 0.5, math.pi + 0.5, 300), 3);
  });

  test('jitter under the slop is still a tap', () {
    final g = wheel()..down(at(0));
    expect(g.move(at(0.02)), 0);
    expect(g.moved, isFalse);
  });

  test('resting on the ring away from a label cannot long press', () {
    final g = wheel();
    expect(g.canLongPress(at(math.pi / 4)), isFalse);
    expect(g.canLongPress(at(-math.pi * 0.75)), isFalse);
    expect(g.canLongPress(const Offset(150, 30)), isTrue);
    expect(g.canLongPress(const Offset(150, 150)), isTrue);
  });

  test('a drag that starts on the select button never scrolls', () {
    final g = wheel()..down(const Offset(150, 150));
    expect(g.move(at(0)) + g.move(at(1.5)), 0);
  });
}
