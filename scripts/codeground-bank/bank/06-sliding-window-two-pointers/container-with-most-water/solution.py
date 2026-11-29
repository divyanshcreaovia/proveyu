def solve(height):
    i, j = 0, len(height) - 1
    best = 0
    while i < j:
        a, b = height[i], height[j]
        if a < b:
            v = a * (j - i)
            i += 1
        else:
            v = b * (j - i)
            j -= 1
        if v > best:
            best = v
    return best
