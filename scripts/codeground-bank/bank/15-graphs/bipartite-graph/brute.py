def solve(n, edges):
    # node x has two copies: x (group A) and x + n (group B); an edge u-v joins u with v + n and v with u + n.
    # The graph is bipartite unless some node ends up joined with its own other copy.
    parent = list(range(2 * n))

    def find(x):
        while parent[x] != x:
            x = parent[x]
        return x

    for u, v in edges:
        parent[find(u)] = find(v + n)
        parent[find(v)] = find(u + n)
    return all(find(x) != find(x + n) for x in range(n))
