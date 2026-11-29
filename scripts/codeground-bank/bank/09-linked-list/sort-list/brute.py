def solve(head):
    vals = []
    while head:
        vals.append(head.val)
        head = head.next
    out = sorted(vals)
    dummy = tail = ListNode()
    for v in out:
        tail.next = ListNode(v)
        tail = tail.next
    return dummy.next
