def solve(grid):
    cols = len(grid[0])
    heights = [0] * (cols + 1)  # a 0 sentinel at the end flushes the stack
    best = 0
    for row in grid:
        for j in range(cols):
            heights[j] = heights[j] + 1 if row[j] else 0
        st = []
        for j in range(cols + 1):
            hj = heights[j]
            while st and heights[st[-1]] >= hj:
                hh = heights[st.pop()]
                w = j - st[-1] - 1 if st else j
                if hh * w > best:
                    best = hh * w
            st.append(j)
    return best
