def solve(head, x):
    small = st = ListNode()
    big = bt = ListNode()
    while head:
        if head.val < x:
            st.next = head
            st = head
        else:
            bt.next = head
            bt = head
        head = head.next
    bt.next = None
    st.next = big.next
    return small.next
