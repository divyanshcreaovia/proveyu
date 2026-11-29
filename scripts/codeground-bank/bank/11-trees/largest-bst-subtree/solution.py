def solve(root):
    best = 0

    def walk(node):  # (is a BST, size, smallest, largest)
        nonlocal best
        if node is None:
            return True, 0, None, None
        lok, ls, lmin, lmax = walk(node.left)
        rok, rs, rmin, rmax = walk(node.right)
        if lok and rok and (lmax is None or lmax < node.val) and (rmin is None or node.val < rmin):
            size = ls + rs + 1
            best = max(best, size)
            return True, size, node.val if lmin is None else lmin, node.val if rmax is None else rmax
        return False, 0, None, None

    walk(root)
    return best
