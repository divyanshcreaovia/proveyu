def solve(root, start):
    parent, src, stack = {root: None}, None, [root]
    while stack:
        n = stack.pop()
        if n.val == start:
            src = n
        for c in (n.left, n.right):
            if c:
                parent[c] = n
                stack.append(c)
    seen, level, minutes = {src}, [src], -1
    while level:
        minutes += 1
        nxt = []
        for n in level:
            for m in (n.left, n.right, parent[n]):
                if m and m not in seen:
                    seen.add(m)
                    nxt.append(m)
        level = nxt
    return minutes
