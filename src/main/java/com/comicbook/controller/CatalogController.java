package com.comicbook.controller;

import com.comicbook.model.Auction;
import com.comicbook.model.Comic;
import com.comicbook.model.SellerProfile;
import com.comicbook.model.enums.AuctionStatus;
import com.comicbook.model.enums.CatalogCategory;
import com.comicbook.security.CustomUserDetails;
import com.comicbook.service.AuctionService;
import com.comicbook.service.ComicService;
import com.comicbook.service.SellerService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class CatalogController {

    private final ComicService comicService;
    private final AuctionService auctionService;
    private final SellerService sellerService;

    public CatalogController(ComicService comicService,
                             AuctionService auctionService,
                             SellerService sellerService) {
        this.comicService = comicService;
        this.auctionService = auctionService;
        this.sellerService = sellerService;
    }

    @GetMapping({"/", "/comics"})
    public String catalogPage(@RequestParam(required = false) String q,
                              @RequestParam(required = false) String genre,
                              @RequestParam(required = false) String condition,
                              @RequestParam(required = false, defaultValue = "newest") String sort,
                              Model model) {
        List<Comic> comics = comicService.searchActiveComics(q, genre, condition, sort);
        List<Auction> featuredAuctions = auctionService.getAllAuctions().stream()
                .filter(a -> a.getStatus() == AuctionStatus.ACTIVE)
                .limit(4)
                .toList();

        model.addAttribute("comics", comics);
        model.addAttribute("featuredAuctions", featuredAuctions);
        model.addAttribute("genres", comicService.getActiveOptions(CatalogCategory.GENRE));
        model.addAttribute("conditions", comicService.getActiveOptions(CatalogCategory.CONDITION));
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("selectedGenre", genre == null ? "" : genre);
        model.addAttribute("selectedCondition", condition == null ? "" : condition);
        model.addAttribute("selectedSort", sort);
        return "catalog/index";
    }

    @GetMapping("/comics/{id}")
    public String comicDetail(@PathVariable String id,
                              @AuthenticationPrincipal CustomUserDetails principal,
                              Model model) {
        Comic comic = comicService.getComicById(id);
        SellerProfile seller = comic.getSellerUid() != null && !comic.getSellerUid().isBlank()
                ? sellerService.getOrCreateProfile(comic.getSellerUid())
                : null;
        boolean saved = principal != null && comicService.isSaved(principal.getUserId(), id);

        List<Comic> related = comicService.searchActiveComics("", null, null, "newest").stream()
                .filter(c -> !c.getId().equals(id))
                .limit(4)
                .toList();

        model.addAttribute("comic", comic);
        model.addAttribute("seller", seller);
        model.addAttribute("saved", saved);
        model.addAttribute("relatedComics", related);
        return "catalog/detail";
    }

    @PostMapping("/comics/{id}/save")
    public String toggleSave(@PathVariable String id,
                             @AuthenticationPrincipal CustomUserDetails principal,
                             RedirectAttributes ra) {
        boolean saved = comicService.toggleSaved(principal.getUserId(), id);
        ra.addFlashAttribute("successMessage", saved ? "Đã lưu truyện vào danh sách yêu thích." : "Đã bỏ lưu truyện.");
        return "redirect:/comics/" + id;
    }

    @GetMapping("/saved")
    public String savedComics(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("comics", comicService.getSavedComics(principal.getUserId()));
        return "catalog/saved";
    }
}
