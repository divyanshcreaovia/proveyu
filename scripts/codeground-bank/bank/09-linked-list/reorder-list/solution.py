def solve(head):
    slow = fast = head
    while fast.next and fast.next.next:
        slow, fast = slow.next, fast.next.next
    second, slow.next = slow.next, None
    prev = None
    while second:
        second.next, prev, second = prev, second, second.next
    a, b = head, prev
    while b:
        an, bn = a.next, b.next
        a.next, b.next = b, an
        a, b = an, bn
    return head
