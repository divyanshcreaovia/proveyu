def solve(n, edges):
    def components(skip):
        parent = list(range(n))

        def find(x):
            while parent[x] != x:
                x = parent[x]
            return x

        count = n
        for i, (u, v) in enumerate(edges):
            if i != skip:
                a, b = find(u), find(v)
                if a != b:
                    parent[a] = b
                    count -= 1
        return count

    base = components(-1)
    return sum(1 for i in range(len(edges)) if components(i) > base)
