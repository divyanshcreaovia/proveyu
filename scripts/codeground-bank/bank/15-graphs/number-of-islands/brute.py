def solve(grid):
    # label propagation: every land cell takes the smallest label among its land neighbours until nothing changes
    rows, cols = len(grid), len(grid[0])
    label = {}
    for i in range(rows):
        for j in range(cols):
            if grid[i][j] == "1":
                label[(i, j)] = i * cols + j
    changed = True
    while changed:
        changed = False
        for (i, j) in list(label):
            for nb in ((i + 1, j), (i - 1, j), (i, j + 1), (i, j - 1)):
                if nb in label and label[nb] < label[(i, j)]:
                    label[(i, j)] = label[nb]
                    changed = True
    return len(set(label.values()))
