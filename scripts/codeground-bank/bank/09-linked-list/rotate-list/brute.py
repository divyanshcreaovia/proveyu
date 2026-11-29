def solve(head, k):
    vals = []
    while head:
        vals.append(head.val)
        head = head.next
    if vals:
        for _ in range(k % len(vals)):
            vals.insert(0, vals.pop())
    dummy = tail = ListNode()
    for v in vals:
        tail.next = ListNode(v)
        tail = tail.next
    return dummy.next
