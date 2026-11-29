def solve(head):
    seen = []
    p = head
    while p:
        for i, q in enumerate(seen):
            if q is p:
                return len(seen) - i
        seen.append(p)
        p = p.next
    return 0
