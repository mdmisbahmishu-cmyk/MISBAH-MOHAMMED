package com.example.data.db

import com.example.domain.PasswordHasher

object SeedData {

    fun defaultSchool(): SchoolEntity = SchoolEntity(
        id = 1L,
        name = "TGMRS & JC Boys-I, Balkonda, Nizamabad District",
        shortName = "TGMRS&JC BALKONDA BOYS -1",
        collegeHeaderName = "TELANGANA MINORITIES RESIDENTIAL JUNIOR COLLEGE BALKONDA (BOYS-1)",
        nonDrawlSchoolLine = "TELANGANA MINORITIES RESIDENTIAL  SCHOOL & JUNIOR COLLEGE",
        nonDrawlPlaceLine = "BALKONDA (B-1)",
        principalReceiptTitle = "Principal TGMRS/JC  Balkonda Boys-1",
        principalShortPlace = "Balkonda Boys-1",
        district = "NIZAMABAD",
        category = "Residential School & Junior College",
        financialYear = "2026-27",
        procPrefix = "Proc.No.G/",
        procSuffix = "/TGMREIS/HYD/",
        readRef1 = "1.G.O.Ms.No.9, Schedule caste development department, Dt: 31.10.2024.",
        readRef2 = "2. Secretary TGMREIS Hyderabad, vide circular Rc.No J/9/06/2019, Dt: 14-11-24.",
        readRef3 = "3. U. O Note No.37021178-B/61/SCSDF/2026 Dated: 16-04-2026.",
        readRef4 = "4. Memo. No B/10869/TGMREIS/2026 Dt: 18-05-26."
    )

    fun defaultVendors(): List<VendorEntity> = listOf(
        VendorEntity(
            id = 1L,
            vendorName = "K.MANJULA (Veg)",
            consolidatedPartyName = "K MANJULA (VEG)",
            bankAccountName = "K.MANJULA",
            accountNumber = "41641147632",
            ifscCode = "SBIN0020389",
            bankName = "SBI",
            branchName = "DICHPALLY",
            panNumber = "EGZPK1087A",
            defaultItPercent = "1",
            vendorCategory = "Vegetables"
        ),
        VendorEntity(
            id = 2L,
            vendorName = "G.NARAYANA CHICKEN CENTER",
            consolidatedPartyName = "G.NARAYANA CHICKEN CENTRE",
            bankAccountName = "G.NARAYANA CHICKEN CENTRE",
            accountNumber = "45589953378",
            ifscCode = "SBIN0020523",
            bankName = "SBI",
            branchName = "BASHIRABAD KAMARPALLY",
            panNumber = "ASVPG4083C",
            defaultItPercent = "1",
            vendorCategory = "Chicken / Poultry"
        ),
        VendorEntity(
            id = 3L,
            vendorName = "SIRI FARMS NIZAMABAD",
            consolidatedPartyName = "SIRI FARMS",
            bankAccountName = "SIRI FARMS NIZAMABAD 7",
            accountNumber = "188902000001047",
            ifscCode = "IOBA0001889",
            bankName = "IOB",
            branchName = "UPPAL HYDERABAD",
            panNumber = "AGLPP3344F",
            defaultItPercent = "2",
            vendorCategory = "Eggs / Farm Supplies"
        ),
        VendorEntity(
            id = 4L,
            vendorName = "K.MANJULA (FRUITS)",
            consolidatedPartyName = "K MANJULA (FRUITS)",
            bankAccountName = "K.MANJULA",
            accountNumber = "41641147632",
            ifscCode = "SBIN0020389",
            bankName = "SBI",
            branchName = "DICHPALLY",
            panNumber = "EGZPK1087A",
            defaultItPercent = "1",
            vendorCategory = "Fruits"
        ),
        VendorEntity(
            id = 5L,
            vendorName = "VIJAYA MILK DISTRIBUTERS",
            consolidatedPartyName = "VIJAYA MILK DISTRIBUTERS",
            bankAccountName = "VIJAYA MILK DISTRIBUTERS",
            accountNumber = "153305500320",
            ifscCode = "ICIC0001533",
            bankName = "ICICI",
            branchName = "NIRMAL",
            panNumber = "AGSPA6474G",
            defaultItPercent = "2",
            vendorCategory = "Milk & Dairy"
        ),
        VendorEntity(
            id = 6L,
            vendorName = "TGMRS JC BALKONDA BOYS-1 BHEEMGAL (LPG&RICE & MUTTON)",
            consolidatedPartyName = "PRINCIPAL LPG,RICE & MUTTON",
            bankAccountName = "PRINCIPAL &SENIOR ASSISTANT BALKONDA BOYS1",
            accountNumber = "36939917311",
            ifscCode = "SBIN0014156",
            bankName = "SBI",
            branchName = "PERKIT",
            panNumber = "",
            defaultItPercent = "0",
            vendorCategory = "Principal Advance",
            isPrincipalAdvanceAccount = true
        )
    )

    fun defaultNovemberBill(): MonthlyBillEntity = MonthlyBillEntity(
        id = 1L,
        schoolId = 1L,
        billType = BillType.DIET.name,
        financialYear = "2026-27",
        billMonth = "NOVEMBER",
        billYear = 2026,
        procNumber = "",
        procDate = "05-12-2026",
        indentNumber = "IR202600012511",
        indentDate = "20-11-2026",
        advancePurpose = "LPG-RICE& MUTTON",
        status = BillStatus.DRAFT.name,
        remarks = "Reference November 2026 Diet & NACOF PMU Provisions Bill Package"
    )

    fun defaultNovemberDietEntries(): List<BillEntryEntity> = listOf(
        BillEntryEntity(
            id = 1L,
            billId = 1L,
            serialNo = 1,
            vendorId = 1L,
            vendorName = "K.MANJULA (Veg)",
            consolidatedPartyName = "K MANJULA (VEG)",
            bankAccountName = "K.MANJULA",
            accountNumber = "41641147632",
            ifscCode = "SBIN0020389",
            bankName = "SBI",
            branchName = "DICHPALLY",
            panNumber = "EGZPK1087A",
            invoiceNumber = "21",
            billDate = "30-11-2026",
            grossAmount = "35125.00",
            itPercent = "1",
            itConfirmed = true,
            itAmount = "351.00",
            gstAmount = "0.00",
            netPayableAmount = "34774.00"
        ),
        BillEntryEntity(
            id = 2L,
            billId = 1L,
            serialNo = 2,
            vendorId = 2L,
            vendorName = "G.NARAYANA CHICKEN CENTER",
            consolidatedPartyName = "G.NARAYANA CHICKEN CENTRE",
            bankAccountName = "G.NARAYANA CHICKEN CENTRE",
            accountNumber = "45589953378",
            ifscCode = "SBIN0020523",
            bankName = "SBI",
            branchName = "BASHIRABAD KAMARPALLY",
            panNumber = "ASVPG4083C",
            invoiceNumber = "1245",
            billDate = "30-11-2026",
            grossAmount = "22236.00",
            itPercent = "1",
            itConfirmed = true,
            itAmount = "222.00",
            gstAmount = "0.00",
            netPayableAmount = "22014.00"
        ),
        BillEntryEntity(
            id = 3L,
            billId = 1L,
            serialNo = 3,
            vendorId = 3L,
            vendorName = "SIRI FARMS NIZAMABAD",
            consolidatedPartyName = "SIRI FARMS",
            bankAccountName = "SIRI FARMS NIZAMABAD 7",
            accountNumber = "188902000001047",
            ifscCode = "IOBA0001889",
            bankName = "IOB",
            branchName = "UPPAL HYDERABAD",
            panNumber = "AGLPP3344F",
            invoiceNumber = "4112",
            billDate = "30-11-2026",
            grossAmount = "17775.00",
            itPercent = "2",
            itConfirmed = true,
            itAmount = "356.00",
            gstAmount = "0.00",
            netPayableAmount = "17419.00"
        ),
        BillEntryEntity(
            id = 4L,
            billId = 1L,
            serialNo = 4,
            vendorId = 4L,
            vendorName = "K.MANJULA (FRUITS)",
            consolidatedPartyName = "K MANJULA (FRUITS)",
            bankAccountName = "K.MANJULA",
            accountNumber = "41641147632",
            ifscCode = "SBIN0020389",
            bankName = "SBI",
            branchName = "DICHPALLY",
            panNumber = "EGZPK1087A",
            invoiceNumber = "19",
            billDate = "30-11-2026",
            grossAmount = "16800.00",
            itPercent = "1",
            itConfirmed = true,
            itAmount = "168.00",
            gstAmount = "0.00",
            netPayableAmount = "16632.00"
        ),
        BillEntryEntity(
            id = 5L,
            billId = 1L,
            serialNo = 5,
            vendorId = 5L,
            vendorName = "VIJAYA MILK DISTRIBUTERS",
            consolidatedPartyName = "VIJAYA MILK DISTRIBUTERS",
            bankAccountName = "VIJAYA MILK DISTRIBUTERS",
            accountNumber = "153305500320",
            ifscCode = "ICIC0001533",
            bankName = "ICICI",
            branchName = "NIRMAL",
            panNumber = "AGSPA6474G",
            invoiceNumber = "318",
            billDate = "30-11-2026",
            grossAmount = "36234.00",
            itPercent = "2",
            itConfirmed = true,
            itAmount = "725.00",
            gstAmount = "0.00",
            netPayableAmount = "35509.00"
        ),
        BillEntryEntity(
            id = 6L,
            billId = 1L,
            serialNo = 6,
            vendorId = 6L,
            vendorName = "TGMRS JC BALKONDA BOYS-1 BHEEMGAL (LPG&RICE & MUTTON)",
            consolidatedPartyName = "PRINCIPAL LPG,RICE & MUTTON",
            bankAccountName = "PRINCIPAL &SENIOR ASSISTANT BALKONDA BOYS1",
            accountNumber = "36939917311",
            ifscCode = "SBIN0014156",
            bankName = "SBI",
            branchName = "PERKIT",
            panNumber = "",
            invoiceNumber = "",
            billDate = "30-11-2026",
            grossAmount = "39620.00",
            grossBreakdownExpression = "24420+1800+13400",
            itPercent = "0",
            itConfirmed = true,
            itAmount = "0.00",
            gstAmount = "0.00",
            netPayableAmount = "39620.00",
            advanceAmount = "39620.00",
            isAdvanceEntry = true,
            remarks = "LPG 24420 + Rice 1800 + Mutton 13400"
        )
    )

    fun defaultNovemberNacofLines(): List<PmuBillLineEntity> {
        data class Row(val sl: Int, val name: String, val mrp: String, val disc: String, val rate: String, val qty: String, val amt: String)
        val rows = listOf(
            Row(1, "Vijaya Sunflower Oil  Litres", "222.00", "12", "195.36", "272.00", "53137.92"),
            Row(2, "Dalda", "220.00", "10", "198.00", "4.47", "885.06"),
            Row(3, "Ghee", "850.00", "6", "799.00", "3.62", "2892.38"),
            Row(4, "Turmeric Powder", "555.00", "8", "510.60", "4.00", "2042.40"),
            Row(5, "Red Chilli Powder", "700.00", "10", "630.00", "25.00", "15750.00"),
            Row(6, "(Dhaniya) Coriander Powder", "590.00", "10", "531.00", "2.00", "1062.00"),
            Row(7, "Rasam Powder", "600.00", "10", "540.00", "1.00", "540.00"),
            Row(8, "Sambar Powder", "950.00", "10", "855.00", "1.00", "855.00"),
            Row(9, "Garam Masala Powder", "980.00", "10", "882.00", "1.00", "882.00"),
            Row(10, "Chicken Masala Powder", "550.00", "10", "495.00", "0.20", "99.00"),
            Row(11, "Bambino Semiya", "147.00", "6", "138.18", "10.00", "1381.80"),
            Row(12, "Coconut Powder", "460.00", "5", "437.00", "4.00", "1748.00"),
            Row(13, "Boost", "553.33", "4", "531.20", "20.00", "10624.00"),
            Row(14, "Tea Powder", "560.00", "3", "543.20", "4.00", "2172.80"),
            Row(15, "Detergent Powder (Surf Excel )", "95.00", "5", "90.25", "5.00", "451.25"),
            Row(16, "Red Gram Dall (Toor Dall)", "159.00", "0", "159.00", "150.00", "23850.00"),
            Row(17, "Green Gram Dall (Moong Dall)", "148.00", "0", "148.00", "150.00", "22200.00"),
            Row(18, "Black Gram Dall (Urad Dall)", "140.00", "0", "140.00", "30.00", "4200.00"),
            Row(19, "Bengal Gram Dall (Chana Dall)", "113.00", "0", "113.00", "30.00", "3390.00"),
            Row(20, "Green Gram (Whole Moong)", "108.00", "0", "108.00", "15.00", "1620.00"),
            Row(21, "Bengal Gram (Whole Chana)", "100.00", "0", "100.00", "20.00", "2000.00"),
            Row(22, "Bobbarlu (Black-Eyed Peas)", "105.00", "0", "105.00", "15.00", "1575.00"),
            Row(23, "Dried Green Peas", "96.00", "0", "96.00", "15.00", "1440.00"),
            Row(24, "Wheat Flour (Atta)", "66.00", "0", "66.00", "30.00", "1980.00"),
            Row(25, "Gram Flour (Besan)", "120.00", "0", "120.00", "10.00", "1200.00"),
            Row(26, "Iddli Ravva", "55.00", "0", "55.00", "50.00", "2750.00"),
            Row(27, "Sugar (White Crystal)", "54.00", "0", "54.00", "50.00", "2700.00"),
            Row(28, "Cumin Seeds (Zeera)", "340.00", "0", "340.00", "3.00", "1020.00"),
            Row(29, "Dry Red Chilli (Whole)", "350.00", "0", "350.00", "3.00", "1050.00"),
            Row(30, "Groundnut (Raw, Shelled)", "175.00", "0", "175.00", "31.00", "5425.00"),
            Row(31, "Sesame Seeds (Till)", "198.00", "0", "198.00", "3.00", "594.00"),
            Row(32, "Dry Coconut (Copra)", "230.00", "0", "230.00", "4.00", "920.00"),
            Row(33, "Cardamom (Elaichi)", "2002.00", "0", "2002.00", "0.30", "600.60"),
            Row(34, "Clove (Lavangalu)", "870.00", "0", "870.00", "0.30", "261.00"),
            Row(35, "Cinnamon (Dallchini)", "281.00", "0", "281.00", "1.00", "281.00"),
            Row(36, "Mustard Seeds", "119.00", "0", "119.00", "4.00", "476.00"),
            Row(37, "Shajeera", "322.00", "0", "322.00", "1.00", "322.00"),
            Row(38, "Bay Leaf", "123.00", "0", "123.00", "1.00", "123.00"),
            Row(39, "Stone Flower (Dagad Phool)", "102.00", "0", "102.00", "1.00", "102.00"),
            Row(40, "Crystal Table Salt (Iodized)", "24.00", "0", "24.00", "50.00", "1200.00"),
            Row(41, "TATA Rock Salt", "24.00", "0", "24.00", "50.00", "1200.00"),
            Row(42, "Poha / Flattened Rice", "73.00", "0", "73.00", "60.00", "4380.00"),
            Row(43, "Puffed Rice (Murmura)", "90.00", "0", "90.00", "25.00", "2250.00"),
            Row(44, "Roasted Chana Dall (Putnalu)", "113.00", "0", "113.00", "5.00", "565.00"),
            Row(45, "Phenyl  Litres", "60.00", "0", "60.00", "10.00", "600.00")
        )
        return rows.map {
            PmuBillLineEntity(
                billId = 1L,
                slNo = it.sl,
                itemName = it.name,
                unit = if (it.name.contains("Litres", ignoreCase = true)) "Litre" else "Kg",
                mrpRate = it.mrp,
                discountPercent = it.disc,
                rateAfterDiscount = it.rate,
                quantity = it.qty,
                amount = it.amt
            )
        }
    }

    fun defaultPmuRateMaster(): List<PmuItemMasterEntity> {
        val catA = listOf(
            Triple("Vijaya Sunflower Oil", "Vijaya", Triple("Litre", "222.00", "12")),
            Triple("Vijaya Groundnut /Palm Oil", "Vijaya", Triple("Litre", "194.00", "12")),
            Triple("Dalda (Vanaspati)", "Dalda", Triple("Kg", "220.00", "10")),
            Triple("Ghee", "Vijaya / Amul / Heritage", Triple("Kg", "850.00", "6")),
            Triple("Turmeric Powder", "Ashirwad/Everest/MDH/Priya", Triple("Kg", "555.00", "8")),
            Triple("Red Chilli Powder", "Ashirwad/Everest/MDH/Priya", Triple("Kg", "700.00", "10")),
            Triple("Coriander Powder", "Ashirwad/Everest/MDH/Priya", Triple("Kg", "590.00", "10")),
            Triple("Rasam Powder", "Everest/MDH/Priya/MTR", Triple("Kg", "600.00", "10")),
            Triple("Sambar Powder", "Ashirwad/Everest/MDH/Priya", Triple("Kg", "950.00", "10")),
            Triple("Garam Masala Powder", "Everest/MDH/Catch/MTR", Triple("Kg", "980.00", "10")),
            Triple("Mutton Masala", "Everest/MDH/Shan/Swastiks", Triple("Kg", "550.00", "10")),
            Triple("Chicken Masala Powder", "Everest/MDH/Shan/Swastiks", Triple("Kg", "550.00", "10")),
            Triple("Asafoetida (Hing)", "LG / Everest", Triple("Kg", "2620.00", "10")),
            Triple("Semiya (Vermicelli)", "Bambino / MTR / Nutrela", Triple("Kg", "147.00", "6")),
            Triple("Sago (Sabudana)", "Swastik / Gangwal", Triple("Kg", "150.00", "5")),
            Triple("Papad", "Lijjat / Haldiram's / Ganesh", Triple("Kg", "275.00", "7")),
            Triple("Coconut Powder (Desiccated)", "KLF / FSSAI-branded", Triple("Kg", "460.00", "5")),
            Triple("Boost (Health Drink)", "Boost (HUL)", Triple("Kg", "553.33", "4")),
            Triple("Tea Powder", "Brooke Bond Red Label / Tata", Triple("Kg", "560.00", "3")),
            Triple("Good Day Biscuits", "Britannia / Sunfeast / Parle", Triple("Pkt", "5.00", "2")),
            Triple("50-50 Biscuits", "Britannia / Sunfeast / Parle", Triple("Pkt", "5.00", "2")),
            Triple("Gulab Jamun Mix", "MTR / Gits / Swastiks", Triple("Kg", "300.00", "2")),
            Triple("Dates (Seedless)", "Lion / Happilo / Tulsi", Triple("Kg", "300.00", "2")),
            Triple("Energy / Protein Bar", "Yoga Bar / RiteBite", Triple("Kg", "2000.00", "5")),
            Triple("Hand Wash Liquid", "Dettol / Savlon / Lifebuoy", Triple("Litre", "417.40", "5")),
            Triple("Surf / Detergent Powder", "Surf Excel / Tide / Wheel", Triple("Kg", "95.00", "5")),
            Triple("Dish Wash", "Vim / Pril / Exo", Triple("Kg/Litre", "250.00", "3"))
        ).map { (name, brand, meta) ->
            val mrp = meta.second.toBigDecimal()
            val disc = meta.third.toBigDecimal()
            val rate = mrp.subtract(mrp.multiply(disc).divide(java.math.BigDecimal("100")))
                .setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
            PmuItemMasterEntity(
                categoryCode = "A",
                categoryLabel = "Category A (Branded)",
                itemType = "BRANDED PROVISIONS",
                itemName = name,
                brand = brand,
                unit = meta.first,
                mrpRate = meta.second,
                discountPercent = meta.third,
                finalRate = rate,
                rateMonth = "OCTOBER-2026"
            )
        }

        val catB = listOf(
            Triple("PULSES & LENTILS", "Red Gram Dal (Toor Dal)", "159.00"),
            Triple("PULSES & LENTILS", "Green Gram Dal (Moong Dal)", "148.00"),
            Triple("PULSES & LENTILS", "Black Gram Dal (Urad Dal)", "140.00"),
            Triple("PULSES & LENTILS", "Bengal Gram Dal (Chana Dal)", "113.00"),
            Triple("WHOLE PULSES", "Green Gram (Whole Moong)", "108.00"),
            Triple("WHOLE PULSES", "Bengal Gram (Whole Chana)", "100.00"),
            Triple("WHOLE PULSES", "Black Gram (Whole Urad)", "98.00"),
            Triple("WHOLE PULSES", "Cowpeas (Alasandalu)", "98.00"),
            Triple("WHOLE PULSES", "Bobbarlu (Black-Eyed Peas)", "105.00"),
            Triple("WHOLE PULSES", "Horse Gram (Ulavalu)", "70.00"),
            Triple("WHOLE PULSES", "Dried Green Peas", "96.00"),
            Triple("WHOLE PULSES", "Dried White Peas", "70.00"),
            Triple("GRAINS & FLOURS", "Wheat Flour (Atta)", "66.00"),
            Triple("GRAINS & FLOURS", "Gram Flour (Besan)", "120.00"),
            Triple("GRAINS & FLOURS", "Finger Millet Flour (Ragi)", "85.00"),
            Triple("GRAINS & FLOURS", "All-Purpose Flour (Maida)", "59.00"),
            Triple("GRAINS & FLOURS", "Bansi Ravva / Broken Wheat", "61.00"),
            Triple("GRAINS & FLOURS", "Bombai Ravva", "55.00"),
            Triple("GRAINS & FLOURS", "Iddli Ravva", "55.00"),
            Triple("SWEETENERS", "Sugar (White Crystal)", "54.00"),
            Triple("SWEETENERS", "Jaggery (Yellow / White)", "70.00"),
            Triple("WHOLE SPICES (DCA)", "Cumin Seeds (Zeera)", "340.00"),
            Triple("WHOLE SPICES (DCA)", "Coriander Seeds (Dhaniyalu)", "198.00"),
            Triple("WHOLE SPICES (DCA)", "Black Pepper (Kali Mirch)", "850.00"),
            Triple("WHOLE SPICES (DCA)", "Dry Red Chilli (Whole)", "350.00"),
            Triple("OILSEEDS", "Groundnut (Raw, Shelled)", "175.00"),
            Triple("OILSEEDS", "Sesame Seeds (Till)", "198.00"),
            Triple("OILSEEDS", "Dry Coconut (Copra)", "230.00")
        ).map { (type, name, rate) ->
            PmuItemMasterEntity(
                categoryCode = "B",
                categoryLabel = "Category B (DCA-Indexed)",
                itemType = type,
                itemName = name,
                unit = "Kg",
                mrpRate = rate,
                discountPercent = "0",
                finalRate = rate,
                rateMonth = "OCTOBER-2026"
            )
        }

        val catC = listOf(
            Triple("NUTS & DRY FRUITS", "Raisins (Kishmish)", "410.00"),
            Triple("SALTS & FLAVORING", "Rock Salt", "24.00"),
            Triple("HIGH-VALUE SPICES", "Nutmeg (Jaiphal)", "499.00"),
            Triple("HIGH-VALUE SPICES", "Mace / Javitri", "490.00"),
            Triple("PROCESSED & RICE", "Puffed Rice (Murmura)", "90.00"),
            Triple("PROCESSED & RICE", "Meal Maker (Soya Chunks)", "95.00"),
            Triple("PROCESSED & RICE", "Pallipatti / Peanut Chikki (Giri Brand)", "211.00"),
            Triple("PROCESSED & RICE", "Till Dal (Sesame Split)", "188.00"),
            Triple("PROCESSED & RICE", "Roasted Chana Dal (Putnalu)", "120.00"),
            Triple("PROCESSED & RICE", "Ragi Millet Seeds (Ragulu)", "45.00"),
            Triple("CLEANING MATERIALS", "Bleaching Powder", "70.00"),
            Triple("SALTS & FLAVORING", "Lemon Salt (Citric Acid)", "61.00"),
            Triple("SALTS & FLAVORING", "Tasting Salt (MSG)", "51.00"),
            Triple("SALTS & FLAVORING", "Cooking Soda", "51.00"),
            Triple("SALTS & FLAVORING", "Sweet Colour (Food Colour)", "51.00"),
            Triple("PROCESSED & RICE", "Poha / Flattened Rice", "73.00"),
            Triple("CLEANING MATERIALS", "Phenyl", "60.00"),
            Triple("NUTS & DRY FRUITS", "Cashew Nuts (W-320 Grade)", "770.00"),
            Triple("HIGH-VALUE SPICES", "Cardamom (Elaichi)", "2002.00"),
            Triple("HIGH-VALUE SPICES", "Star Anise", "101.00"),
            Triple("NUTS & DRY FRUITS", "Almonds (Badam)", "249.00"),
            Triple("LOW-VALUE SPICES", "Mustard Seeds", "119.00"),
            Triple("LOW-VALUE SPICES", "Fenugreek Seeds (Menthulu)", "81.00"),
            Triple("LOW-VALUE SPICES", "Shajeera", "322.00"),
            Triple("LOW-VALUE SPICES", "Bay Leaf", "123.00"),
            Triple("LOW-VALUE SPICES", "Carom Seeds (Vaamu)", "250.00"),
            Triple("HIGH-VALUE SPICES", "Clove (Lavang)", "870.00"),
            Triple("LOW-VALUE SPICES", "Stone Flower (Dagad Phool)", "102.00"),
            Triple("LOW-VALUE SPICES", "Poppy Seeds (Gasagasalu)", "399.00"),
            Triple("LOW-VALUE SPICES", "Kapok Buds (Maratha Moggu)", "298.00"),
            Triple("LOW-VALUE SPICES", "Kasturi Methi", "99.00"),
            Triple("SALTS & FLAVORING", "Table Salt (Iodized)", "24.00"),
            Triple("HIGH-VALUE SPICES", "Cinnamon (Dalchini)", "281.00")
        ).map { (type, name, rate) ->
            PmuItemMasterEntity(
                categoryCode = "C",
                categoryLabel = "Category C (Fixed Annual)",
                itemType = type,
                itemName = name,
                unit = if (name == "Phenyl") "Litre" else "Kg",
                mrpRate = rate,
                discountPercent = "0",
                finalRate = rate,
                rateMonth = "NOVEMBER-2026"
            )
        }

        return catA + catB + catC
    }

    fun defaultUsers(): List<UserEntity> {
        fun makeUser(username: String, fullName: String, role: UserRole, pass: String): UserEntity {
            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hashPassword(pass, salt)
            return UserEntity(
                username = username,
                fullName = fullName,
                role = role.name,
                passwordHash = hash,
                passwordSalt = salt
            )
        }
        return listOf(
            makeUser("admin", "Principal / FMS Administrator", UserRole.ADMIN, "admin123"),
            makeUser("operator", "Senior Assistant (Data Entry)", UserRole.OPERATOR, "oper123"),
            makeUser("officer", "Finance Officer / Reviewer", UserRole.OFFICER, "off123")
        )
    }
}
