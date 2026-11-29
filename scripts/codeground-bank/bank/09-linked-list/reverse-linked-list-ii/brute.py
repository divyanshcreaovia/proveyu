def solve(head, left, right):
    vals = []
    while head:
        vals.append(head.val)
        head = head.next
    out = vals[:left - 1] + vals[left - 1:right][::-1] + vals[right:]
    dummy = tail = ListNode()
    for v in out:
        tail.next = ListNode(v)
        tail = tail.next
    return dummy.next
