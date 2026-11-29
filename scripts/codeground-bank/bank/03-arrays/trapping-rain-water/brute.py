def solve(height):
    n = len(height)
    return sum(min(max(height[:i + 1]), max(height[i:])) - height[i] for i in range(n))
