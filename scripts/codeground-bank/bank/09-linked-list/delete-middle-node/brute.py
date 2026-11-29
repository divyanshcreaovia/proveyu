def solve(head):
    vals = []
    while head:
        vals.append(head.val)
        head = head.next
    out = vals[:len(vals) // 2] + vals[len(vals) // 2 + 1:]
    dummy = tail = ListNode()
    for v in out:
        tail.next = ListNode(v)
        tail = tail.next
    return dummy.next
