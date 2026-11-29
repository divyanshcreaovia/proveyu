def solve(head):
    last = None
    p = head
    while p:
        if p.val != 9:
            last = p
        p = p.next
    if last is None:
        last = ListNode(0, head)
        head = last
    last.val += 1
    p = last.next
    while p:
        p.val = 0
        p = p.next
    return head
