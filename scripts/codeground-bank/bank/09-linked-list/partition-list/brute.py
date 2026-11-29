def solve(head, x):
    vals = []
    while head:
        vals.append(head.val)
        head = head.next
    out = [v for v in vals if v < x] + [v for v in vals if v >= x]
    dummy = tail = ListNode()
    for v in out:
        tail.next = ListNode(v)
        tail = tail.next
    return dummy.next
