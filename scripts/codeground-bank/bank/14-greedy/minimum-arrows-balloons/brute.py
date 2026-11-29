def solve(points):
    # shoot repeatedly at the smallest right end among the balloons still in the air
    left = list(points)
    arrows = 0
    while left:
        x = min(b for a, b in left)
        left = [p for p in left if not (p[0] <= x <= p[1])]
        arrows += 1
    return arrows
