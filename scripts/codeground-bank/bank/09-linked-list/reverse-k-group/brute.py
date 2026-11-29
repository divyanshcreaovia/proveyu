def solve(head, k):
    vals = []
    while head:
        vals.append(head.val)
        head = head.next
    out = []
    for i in range(0, len(vals), k):
        part = vals[i:i + k]
        out.extend(part[::-1] if len(part) == k else part)
    dummy = tail = ListNode()
    for v in out:
        tail.next = ListNode(v)
        tail = tail.next
    return dummy.next
