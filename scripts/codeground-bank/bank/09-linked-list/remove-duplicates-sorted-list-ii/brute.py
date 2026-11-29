def solve(head):
    vals = []
    while head:
        vals.append(head.val)
        head = head.next
    dummy = tail = ListNode()
    for v in vals:
        if vals.count(v) == 1:
            tail.next = ListNode(v)
            tail = tail.next
    return dummy.next
