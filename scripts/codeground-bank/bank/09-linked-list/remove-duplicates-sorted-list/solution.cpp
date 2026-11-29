ListNode* solve(ListNode* head) {
    ListNode dummy(0);
    ListNode* t = &dummy;
    for (ListNode* p = head; p; p = p->next)
        if (t == &dummy || t->val != p->val) { t->next = p; t = p; }
    t->next = nullptr;
    return dummy.next;
}
