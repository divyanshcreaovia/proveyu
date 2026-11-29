def solve(l1, l2):
    dummy = tail = ListNode()
    while l1 and l2:
        if l2.val < l1.val:
            tail.next, l2 = l2, l2.next
        else:
            tail.next, l1 = l1, l1.next
        tail = tail.next
    tail.next = l1 or l2
    return dummy.next
