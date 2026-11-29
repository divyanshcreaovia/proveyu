def solve(head):
    vals = []
    while head:
        vals.append(head.val)
        head = head.next
    out = []
    while vals:
        out.append(vals.pop(0))
        if vals:
            out.append(vals.pop())
    dummy = tail = ListNode()
    for v in out:
        tail.next = ListNode(v)
        tail = tail.next
    return dummy.next
