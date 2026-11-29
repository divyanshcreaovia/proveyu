def solve(root):
    res, level, ltr = [], [root] if root else [], True
    while level:
        vals = [n.val for n in level]
        res.append(vals if ltr else vals[::-1])
        ltr = not ltr
        level = [c for n in level for c in (n.left, n.right) if c]
    return res
