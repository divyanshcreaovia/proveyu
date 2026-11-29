def solve(heights):
    prev2, prev1 = 0, 0  # cost to reach stone i - 2 and stone i - 1
    for i in range(1, len(heights)):
        h = heights[i]
        cur = prev1 + abs(h - heights[i - 1])
        if i >= 2:
            cur = min(cur, prev2 + abs(h - heights[i - 2]))
        prev2, prev1 = prev1, cur
    return prev1
