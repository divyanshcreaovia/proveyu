def solve(grid):
    r, c = len(grid), len(grid[0])
    parent = {(i, j): (i, j) for i in range(r) for j in range(c) if grid[i][j]}

    def find(x):
        while parent[x] != x:
            x = parent[x]
        return x

    for (i, j) in list(parent):
        for a, b in ((i + 1, j), (i, j + 1)):
            if (a, b) in parent:
                parent[find((i, j))] = find((a, b))
    sizes = {}
    for x in parent:
        sizes[find(x)] = sizes.get(find(x), 0) + 1
    return max(sizes.values()) if sizes else 0
