def solve(head, n):
    vals = []
    while head:
        vals.append(head.val)
        head = head.next
    del vals[len(vals) - n]
    dummy = tail = ListNode()
    for v in vals:
        tail.next = ListNode(v)
        tail = tail.next
    return dummy.next
