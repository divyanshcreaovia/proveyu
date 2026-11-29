from fractions import Fraction


def solve(target, position, speed):
    # a car leads a fleet when every car ahead of it arrives strictly earlier
    times = [Fraction(target - p, s) for p, s in zip(position, speed)]
    n = len(position)
    return sum(1 for i in range(n) if all(times[j] < times[i] for j in range(n) if position[j] > position[i]))
