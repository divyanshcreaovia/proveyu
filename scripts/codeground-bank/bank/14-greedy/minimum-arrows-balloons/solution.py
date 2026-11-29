def solve(points):
    arrows = 0
    last = None
    for a, b in sorted(points, key=lambda p: p[1]):
        if last is None or a > last:
            arrows += 1
            last = b
    return arrows
