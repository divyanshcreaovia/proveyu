def solve(root, target, k):
    parent, start, stack = {root: None}, None, [root]
    while stack:
        n = stack.pop()
        if n.val == target:
            start = n
        for c in (n.left, n.right):
            if c:
                parent[c] = n
                stack.append(c)
    seen, level = {start}, [start]
    for _ in range(k):
        nxt = []
        for n in level:
            for m in (n.left, n.right, parent[n]):
                if m and m not in seen:
                    seen.add(m)
                    nxt.append(m)
        level = nxt
        if not level:
            break
    return sorted(n.val for n in level)
