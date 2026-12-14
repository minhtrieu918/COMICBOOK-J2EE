package com.comicbook;

import com.comicbook.model.Auction;
import com.comicbook.model.Comic;
import com.comicbook.model.User;
import com.comicbook.model.Wallet;
import com.comicbook.model.enums.AuctionStatus;
import com.comicbook.model.enums.OrderStatus;
import com.comicbook.repository.AuctionRepository;
import com.comicbook.repository.ComicRepository;
import com.comicbook.repository.UserRepository;
import com.comicbook.repository.WalletRepository;
import com.comicbook.security.PasswordValidator;
import com.comicbook.service.AuctionService;
import com.comicbook.service.CartService;
import com.comicbook.service.OrderService;
import com.comicbook.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:comicbook_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ComicBookApplicationTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ComicRepository comicRepository;
    @Autowired private AuctionRepository auctionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OrderService orderService;
    @Autowired private AuctionService auctionService;
    @Autowired private WalletService walletService;
    @Autowired private WalletRepository walletRepository;

    @Test
    void contextLoadsAndSeedsComzoneDataset() {
        assertThat(comicRepository.count()).isGreaterThanOrEqualTo(100);
        assertThat(auctionRepository.count()).isGreaterThanOrEqualTo(15);
        assertThat(userRepository.findByEmailIgnoreCase("admin@comicbook.vn")).isPresent();
        assertThat(userRepository.findByEmailIgnoreCase("buyer@comicbook.vn")).isPresent();
    }

    @Test
    void passwordPolicyMatchesRequirements() {
        assertThat(PasswordValidator.validateStrongPassword("weak")).isNotNull();
        assertThat(PasswordValidator.validateStrongPassword("NoSpecial1")).isNotNull();
        assertThat(PasswordValidator.validateStrongPassword("Strong@123")).isNull();
    }

    @Test
    void publicPagesRenderCleanlyWithoutTemplateErrors() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("ComicBook")));
        mockMvc.perform(get("/auctions")).andExpect(status().isOk());
        mockMvc.perform(get("/exchange")).andExpect(status().isOk());
        mockMvc.perform(get("/auth/login")).andExpect(status().isOk());
        mockMvc.perform(get("/auth/register")).andExpect(status().isOk());
        mockMvc.perform(get("/admin")).andExpect(status().is3xxRedirection());
    }

    @Test
    @WithUserDetails("admin@comicbook.vn")
    void adminAndSellerPagesRenderForAdmin() throws Exception {
        mockMvc.perform(get("/admin")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/sell-requests")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/orders")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/auctions")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/moderation")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/users")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/catalog")).andExpect(status().isOk());
        mockMvc.perform(get("/seller")).andExpect(status().isOk());
        mockMvc.perform(get("/wallet")).andExpect(status().isOk());
        mockMvc.perform(get("/profile")).andExpect(status().isOk());
    }

    @Test
    void checkoutAndAuctionFlowsWorkTransactionally() {
        User buyer = userRepository.findByEmailIgnoreCase("buyer@comicbook.vn").orElseThrow();
        Comic comic = comicRepository.findByStatusAndDeletedFalseOrderByCreatedAtDesc("active")
                .stream().filter(c -> c.getStock() >= 1).findFirst().orElseThrow();
        int stockBefore = comic.getStock();

        CartService.CartItem item = new CartService.CartItem(comic, 1);
        var orders = orderService.checkoutCart(buyer, List.of(item), "123 Lê Lợi, Q.1, TP.HCM", "0901000004", "Ví ComicBook");
        assertThat(orders).hasSize(1);
        assertThat(comicRepository.findById(comic.getId()).orElseThrow().getStock()).isEqualTo(stockBefore - 1);

        Auction activeAuction = auctionRepository.findAll().stream()
                .filter(a -> a.getStatus() == AuctionStatus.ACTIVE && !buyer.getId().equals(a.getSellerUid()))
                .findFirst().orElseThrow();
        auctionService.placeDeposit(activeAuction.getId(), buyer.getId());
        BigDecimal nextBid = activeAuction.getMinimumNextBid();
        auctionService.placeBid(activeAuction.getId(), buyer, nextBid);

        Auction updated = auctionRepository.findById(activeAuction.getId()).orElseThrow();
        assertThat(updated.getCurrentBid()).isEqualByComparingTo(nextBid);
        assertThat(updated.getHighestBidderUid()).isEqualTo(buyer.getId());
    }

    @Test
    void walletWithdrawHoldsBalanceAndOrderCancelRefunds() {
        User buyer = userRepository.findByEmailIgnoreCase("buyer@comicbook.vn").orElseThrow();
        Wallet wallet = walletService.getOrCreateWallet(buyer.getId());
        wallet.setWithdrawableBalance(wallet.getWithdrawableBalance().add(BigDecimal.valueOf(50000)));
        walletRepository.save(wallet);

        BigDecimal balanceBefore = wallet.getBalance();
        walletService.createWalletRequest(buyer.getId(), "withdraw", BigDecimal.valueOf(50000), "Bank", "VCB 123456");
        Wallet heldWallet = walletService.getOrCreateWallet(buyer.getId());
        assertThat(heldWallet.getBalance()).isEqualByComparingTo(balanceBefore.subtract(BigDecimal.valueOf(50000)));
        assertThat(heldWallet.getHeldBalance()).isGreaterThanOrEqualTo(BigDecimal.valueOf(50000));

        var req = walletService.getUserRequests(buyer.getId()).get(0);
        walletService.reviewWalletRequest(req.getId(), buyer.getId(), false);
        Wallet restored = walletService.getOrCreateWallet(buyer.getId());
        assertThat(restored.getBalance()).isEqualByComparingTo(balanceBefore);

        Comic comic = comicRepository.findByStatusAndDeletedFalseOrderByCreatedAtDesc("active")
                .stream().filter(c -> c.getStock() >= 1).findFirst().orElseThrow();
        int stockBefore = comic.getStock();
        BigDecimal buyerBalBefore = restored.getBalance();
        var orders = orderService.checkoutCart(buyer, List.of(new CartService.CartItem(comic, 1)),
                "456 Nguyễn Huệ, Q.1", "0901000004", "Ví ComicBook");
        var order = orders.get(0);

        orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED, buyer.getId(), true);
        assertThat(comicRepository.findById(comic.getId()).orElseThrow().getStock()).isEqualTo(stockBefore);
        assertThat(walletService.getOrCreateWallet(buyer.getId()).getBalance()).isEqualByComparingTo(buyerBalBefore);
        assertThatThrownBy(() -> orderService.updateOrderStatus(order.getId(), OrderStatus.SHIPPING, buyer.getId(), true))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @WithUserDetails("buyer@comicbook.vn")
    void paginationAndApiEndpointsRespondCleanly() throws Exception {
        mockMvc.perform(get("/comics").param("page", "0").param("size", "16"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications/unread-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").exists());

        Auction activeAuction = auctionRepository.findAll().stream()
                .filter(a -> a.getStatus() == AuctionStatus.ACTIVE)
                .findFirst().orElseThrow();
        mockMvc.perform(get("/api/auctions/" + activeAuction.getId() + "/state"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentBid").exists());
    }
}
