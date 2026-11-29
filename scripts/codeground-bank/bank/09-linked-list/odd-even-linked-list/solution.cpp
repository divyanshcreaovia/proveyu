ListNode* solve(ListNode* head) {
    ListNode d1(0), d2(0);
    ListNode* t[2] = {&d1, &d2};
    int i = 0;
    for (ListNode* p = head; p; p = p->next, i ^= 1) { t[i]->next = p; t[i] = p; }
    t[1]->next = nullptr;
    t[0]->next = d2.next;
    return d1.next;
}
