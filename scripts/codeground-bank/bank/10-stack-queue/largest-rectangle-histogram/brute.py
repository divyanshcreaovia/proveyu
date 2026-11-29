def solve(heights):
    best = 0
    n = len(heights)
    for i in range(n):
        m = heights[i]
        for j in range(i, n):
            m = min(m, heights[j])
            best = max(best, m * (j - i + 1))
    return best
