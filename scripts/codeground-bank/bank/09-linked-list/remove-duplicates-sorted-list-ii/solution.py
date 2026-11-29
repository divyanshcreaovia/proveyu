def solve(head):
    dummy = tail = ListNode()
    cur = head
    while cur:
        if cur.next and cur.next.val == cur.val:
            v = cur.val
            while cur and cur.val == v:
                cur = cur.next
        else:
            tail.next = cur
            tail = cur
            cur = cur.next
    tail.next = None
    return dummy.next
